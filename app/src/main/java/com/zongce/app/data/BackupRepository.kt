// 备份保留全学年原图，恢复先校验预览，再用新主键一次性合并，绝不覆盖原记录。
package com.zongce.app.data

import android.app.Application
import android.net.Uri
import android.util.Log
import com.zongce.app.widget.WidgetRefresh
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.IOException

internal data class BackupSummary(val records: Int, val photos: Int, val skipped: Int = 0)

internal class RestorePreview(
    val archive: StagedBackup,
    val local: List<RecordWithPhotos>,
    val additions: List<RecordWithPhotos>
) : Closeable {
    val summary = BackupSummary(
        additions.size, additions.sumOf { it.photos.size }, archive.items.size - additions.size
    )

    override fun close() = archive.close()
}

/** 由 BackupViewModel 在同一 IO 作用域内持有和释放预览，避免跨调度器返回时遗失临时文件。 */
internal class BackupRepository(private val app: Application) {
    private val dao = AppDatabase.get(app).awardDao()
    private val photos = PhotoStore(app)

    suspend fun backup(destination: Uri): BackupSummary {
        // 不在持锁期间等待外部文档提供方写入，也不把不完整的原图集交给用户。
        val snapshot = File.createTempFile("jicun-", ".backup", app.cacheDir)
        try {
            val summary = recordWrites.withLock {
                val items = dao.allWithPhotos().first()
                snapshot.outputStream().use { BackupArchive.write(it, items, photos::photoFile) }
                BackupSummary(items.size, items.sumOf { it.photos.size })
            }
            currentCoroutineContext().ensureActive()
            val size = snapshot.length()
            val target = app.contentResolver.openOutputStream(destination, "wt")
                ?: throw IOException("无法写入备份")
            target.use { output ->
                snapshot.inputStream().use { input ->
                    if (size <= 0 || input.copyTo(output, 64 * 1024) != size) {
                        throw IOException("备份写入不完整")
                    }
                }
            }
            return summary
        } finally {
            snapshot.delete()
        }
    }

    suspend fun preview(source: Uri): RestorePreview {
        val context = currentCoroutineContext()
        val check = { context.ensureActive() }
        var staged: StagedBackup? = null
        try {
            val input = app.contentResolver.openInputStream(source) ?: throw IOException("无法打开备份")
            val archive = input.use { BackupArchive.read(it, app.cacheDir, check).also { staged = it } }
            return recordWrites.withLock {
                val local = dao.allWithPhotos().first()
                val additions = RestorePlan.additions(local, archive, check, photos::photoFile)
                RestorePreview(archive, local, additions)
            }
        } catch (e: Exception) {
            staged?.close()
            throw e
        }
    }

    suspend fun restore(preview: RestorePreview): BackupSummary = preview.use {
        recordWrites.withLock {
            if (dao.allWithPhotos().first() != preview.local) {
                throw IOException("本机记录已变更，请重新预览")
            }
            val created = mutableSetOf<String>()
            val names = mutableMapOf<String, String>()
            try {
                for (item in preview.additions) {
                    for (photo in item.photos) {
                        currentCoroutineContext().ensureActive()
                        names.getOrPut(photo.fileName) {
                            val file = preview.archive.photoFile(photo.fileName)
                            photos.restore(photo.fileName, file) { created.add(it) }
                        }
                    }
                }
                currentCoroutineContext().ensureActive()
                dao.restoreRecords(preview.additions, names)
            } catch (e: Exception) {
                // 即使遇到提交后取消，也只清理本次新建且数据库中无人使用的文件。
                withContext(NonCancellable) {
                    try {
                        photos.deleteAll(created.filter { dao.photoReferenceCount(it) == 0 })
                    } catch (cleanup: Exception) {
                        Log.w("Backup", "暂时无法清理未引用的原图", cleanup)
                    }
                }
                throw e
            }
            WidgetRefresh.refresh(app)
            preview.summary
        }
    }
}
