// 照片全部导入后才提交记录，失败或移除照片时只清理确认无引用的文件。
package com.zongce.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class RecordSave(
    private val dao: AwardDao,
    private val deleteFiles: (List<String>) -> Unit,
    private val onCleanupFailure: (Exception) -> Unit
) {
    class ImportFailure(val number: Int, cause: Exception) : Exception(cause)

    suspend fun <T> save(
        record: AwardRecord,
        sources: List<T>,
        removedIds: List<Long>,
        importPhoto: (T) -> Pair<String, String>
    ) {
        val imported = ArrayList<Pair<String, String>>(sources.size)
        val removed = try {
            sources.forEachIndexed { index, source ->
                currentCoroutineContext().ensureActive()
                try {
                    imported += importPhoto(source)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw ImportFailure(index + 1, e)
                }
            }
            currentCoroutineContext().ensureActive()
            dao.saveWithPhotos(record, imported, removedIds)
        } catch (e: Exception) {
            // 已经导入的照片可能复用了其他记录的原图，不能直接按本次文件名删除。
            cleanup(imported.mapTo(mutableSetOf()) { it.first })
            throw e
        }
        cleanup(removed)
    }

    private suspend fun cleanup(candidates: Set<String>) {
        if (candidates.isEmpty()) return
        withContext(NonCancellable) {
            try {
                val orphan = candidates.filter { dao.photoReferenceCount(it) == 0 }
                if (orphan.isNotEmpty()) deleteFiles(orphan)
            } catch (e: Exception) {
                // 记录已提交时，清理异常不能诱导用户再次新建同一条记录。
                onCleanupFailure(e)
            }
        }
    }
}
