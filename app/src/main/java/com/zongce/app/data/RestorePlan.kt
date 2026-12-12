// 只对字段相同的本机记录读取原图，保留相同内容在原备份中的实际份数。
package com.zongce.app.data

import java.io.File
import java.security.MessageDigest

internal object RestorePlan {
    private data class Key(val record: AwardRecord, val photos: List<Pair<String, String>>)

    private fun RecordWithPhotos.fields() = record.copy(id = 0, createdAt = 0, updatedAt = 0)

    fun additions(
        local: List<RecordWithPhotos>,
        archive: StagedBackup,
        checkCancelled: () -> Unit = {},
        photoFile: (String) -> File
    ): List<RecordWithPhotos> {
        val candidates = archive.items.mapTo(hashSetOf()) { it.fields() }
        val available = mutableMapOf<Key, Int>()
        val digests = mutableMapOf<String, String>()
        val buffer = ByteArray(64 * 1024)

        fun digest(name: String) = digests.getOrPut(name) {
            val file = photoFile(name)
            // 缺失的原图不能作为已完整恢复的依据。
            if (!file.isFile) return@getOrPut ""
            val hash = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                while (true) {
                    checkCancelled()
                    val count = input.read(buffer)
                    if (count < 0) break
                    hash.update(buffer, 0, count)
                }
            }
            hash.digest().joinToString("") { "%02x".format(it) }
        }

        for (item in local) {
            checkCancelled()
            val fields = item.fields()
            if (fields !in candidates) continue
            val key = Key(fields, item.photos.map { digest(it.fileName) to it.takenAt })
            available[key] = (available[key] ?: 0) + 1
        }
        return archive.items.filter { item ->
            checkCancelled()
            val key = Key(item.fields(), item.photos.map { archive.photoDigest(it.fileName) to it.takenAt })
            val count = available[key] ?: 0
            if (count > 0) available[key] = count - 1
            count == 0
        }
    }
}
