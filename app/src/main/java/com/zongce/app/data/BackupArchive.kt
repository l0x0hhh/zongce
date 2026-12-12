// .jicun 备份分块校验整包与原图，恢复可随时取消，取消时清理本次临时文件。
package com.zongce.app.data

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

/** 只持有本次创建的临时文件，归档中的名字永远不参与本地路径拼接。 */
internal class StagedBackup(
    val items: List<RecordWithPhotos>,
    private val files: MutableMap<String, File>,
    private val digests: MutableMap<String, String>
) : Closeable {
    fun photoFile(fileName: String): File = files[fileName] ?: throw IOException("备份中找不到这张照片")
    fun photoDigest(fileName: String): String = digests[fileName] ?: throw IOException("备份中找不到这张照片")

    override fun close() {
        files.values.forEach { it.delete() }
        files.clear()
        digests.clear()
    }
}

internal object BackupArchive {
    private val MAGIC = "JICUNBK\n".toByteArray(Charsets.US_ASCII)
    private const val VERSION = 1
    private const val BUFFER_SIZE = 64 * 1024
    private const val MIB = 1024 * 1024
    private const val MAX_RECORDS = 10_000
    private const val MAX_PHOTOS = 30_000
    private const val MAX_TEXT_BYTES = 16 * MIB
    private const val MAX_PHOTO_BYTES = 256L * MIB
    private const val MAX_TOTAL_BYTES = 8L * 1024 * MIB
    private const val HEX = "0123456789abcdef"
    private val PHOTO_NAME = Regex(
        "[a-zA-Z0-9][a-zA-Z0-9_-]{0,127}\\.(?i:jpg|jpeg|png|heic|heif|gif|webp|avif|bmp|tiff?)"
    )

    /** 数值使用大端序，文字是 Int 字节长度和 UTF-8 内容。流由调用方关闭。 */
    fun write(output: OutputStream, items: List<RecordWithPhotos>, photoFile: (String) -> File) {
        val digest = MessageDigest.getInstance("SHA-256")
        val checked = DigestOutputStream(output, digest)
        val data = DataOutputStream(checked.buffered(BUFFER_SIZE))
        val limits = Limits()
        fun text(value: String) {
            if (value.length > MIB) invalid("单个字段超过 1 MiB")
            val bytes = value.encodeToByteArray(throwOnInvalidSequence = true)
            data.writeInt(limits.textSize(bytes.size))
            data.write(bytes)
        }

        data.write(MAGIC)
        data.writeInt(VERSION)
        data.writeInt(limits.recordCount(items.size))
        for ((record, photos) in items) {
            limits.record(record)
            data.writeLong(record.id)
            text(record.wuyu)
            text(record.awardName)
            text(record.awardDate)
            text(record.level)
            text(record.grade)
            text(record.role)
            text(record.issuer)
            text(record.note)
            data.writeLong(record.createdAt)
            data.writeLong(record.updatedAt)
            data.writeInt(limits.photoCount(photos.size))
            for (photo in photos) {
                limits.photo(record.id, photo)
                data.writeLong(photo.id)
                text(photo.fileName)
                text(photo.takenAt)
            }
        }

        // 按清单首次引用顺序存放原图。多次引用同一文件只占一份空间。
        val buffer = ByteArray(BUFFER_SIZE)
        data.writeInt(limits.names.size)
        for (name in limits.names) {
            val file = photoFile(name)
            val length = file.length()
            if (length == 0L || !file.isFile) invalid("有原图缺失或为空，请先补齐照片")
            val size = limits.imageSize(length)
            data.writeLong(size)
            DataInputStream(file.inputStream()).use { source ->
                copyExactly(source, data, size, buffer)
                if (source.read() != -1) invalid("原图发生变化，请重新备份")
            }
        }
        data.flush()
        checked.on(false)
        data.write(digest.digest())
        data.flush()
    }

    /** 完整校验通过才返回暂存结果。校验用于发现损坏，不提供加密或来源认证。 */
    fun read(
        input: InputStream,
        cacheDir: File,
        checkCancelled: () -> Unit = {}
    ): StagedBackup {
        val digest = MessageDigest.getInstance("SHA-256")
        val checked = DigestInputStream(input.buffered(BUFFER_SIZE), digest)
        val data = DataInputStream(checked)
        val limits = Limits()
        fun text(): String {
            val bytes = ByteArray(limits.textSize(data.readInt()))
            data.readFully(bytes)
            return bytes.decodeToString(throwOnInvalidSequence = true)
        }

        val files = mutableMapOf<String, File>()
        val digests = mutableMapOf<String, String>()
        var complete = false
        try {
            checkCancelled()
            val magic = ByteArray(MAGIC.size)
            data.readFully(magic)
            if (!magic.contentEquals(MAGIC)) invalid("请选择暨存生成的 .jicun 备份")
            if (data.readInt() != VERSION) invalid("不支持此备份版本，请检查应用更新")
            val items = List(limits.recordCount(data.readInt())) {
                checkCancelled()
                val record = AwardRecord(
                    id = data.readLong(),
                    wuyu = text(),
                    awardName = text(),
                    awardDate = text(),
                    level = text(),
                    grade = text(),
                    role = text(),
                    issuer = text(),
                    note = text(),
                    createdAt = data.readLong(),
                    updatedAt = data.readLong()
                )
                limits.record(record)
                val photos = List(limits.photoCount(data.readInt())) {
                    checkCancelled()
                    AwardPhoto(
                        id = data.readLong(),
                        recordId = record.id,
                        fileName = text(),
                        takenAt = text()
                    ).also { limits.photo(record.id, it) }
                }
                RecordWithPhotos(record, photos)
            }
            if (data.readInt() != limits.names.size) invalid("备份原图数量与清单不一致")
            val buffer = ByteArray(BUFFER_SIZE)
            val imageDigest = MessageDigest.getInstance("SHA-256")
            for (name in limits.names) {
                checkCancelled()
                val size = limits.imageSize(data.readLong())
                val file = File.createTempFile("jicun-", ".stage", cacheDir)
                files[name] = file
                DigestOutputStream(file.outputStream(), imageDigest).use {
                    copyExactly(data, it, size, buffer, checkCancelled)
                }
                // digest() 自动重置本张原图的摘要，后续去重无需重读暂存文件。
                digests[name] = imageDigest.digest().hex()
            }
            checkCancelled()
            checked.on(false)
            val expected = ByteArray(digest.digestLength)
            data.readFully(expected)
            if (!MessageDigest.isEqual(expected, digest.digest()) || data.read() != -1) {
                invalid("备份内容校验失败，请重新选择完整备份")
            }
            checkCancelled()
            return StagedBackup(items, files, digests).also { complete = true }
        } catch (e: EOFException) {
            throw IOException("备份文件不完整，请重新选择文件", e)
        } finally {
            if (!complete) files.values.forEach { it.delete() }
        }
    }

    private fun ByteArray.hex(): String = buildString(size * 2) {
        for (byte in this@hex) {
            val value = byte.toInt() and 0xff
            append(HEX[value ushr 4])
            append(HEX[value and 15])
        }
    }

    private fun copyExactly(
        source: DataInputStream,
        target: OutputStream,
        size: Long,
        buffer: ByteArray,
        checkCancelled: () -> Unit = {}
    ) {
        var remaining = size
        while (remaining > 0) {
            checkCancelled()
            val count = minOf(remaining, buffer.size.toLong()).toInt()
            source.readFully(buffer, 0, count)
            target.write(buffer, 0, count)
            remaining -= count
        }
    }

    /** 读写共用上限，长度和数量必须在分配内存或写入磁盘之前验证。 */
    private class Limits {
        val names = linkedSetOf<String>()
        private val recordIds = mutableSetOf<Long>()
        private val photoIds = mutableSetOf<Long>()
        private var textBytes = 0
        private var imageBytes = 0L

        fun recordCount(count: Int): Int {
            if (count !in 0..MAX_RECORDS) invalid("备份记录数量异常或超过 1 万条")
            return count
        }

        fun record(record: AwardRecord) {
            if (record.id <= 0L || !recordIds.add(record.id)) invalid("备份记录编号异常")
            if (record.wuyu.isNotBlank() && record.wuyu !in WUYU_LIST) invalid("备份五育分类异常")
        }

        fun photoCount(count: Int): Int {
            if (count !in 0..(MAX_PHOTOS - photoIds.size)) invalid("备份照片数量异常或超过 3 万张")
            return count
        }

        fun photo(owner: Long, photo: AwardPhoto) {
            if (photo.id <= 0L || !photoIds.add(photo.id) || photo.recordId != owner) {
                invalid("备份照片编号或归属异常")
            }
            if (!PHOTO_NAME.matches(photo.fileName)) invalid("备份中的照片名称异常")
            names.add(photo.fileName)
        }

        fun textSize(size: Int): Int {
            if (size !in 0..MIB || textBytes + size > MAX_TEXT_BYTES) {
                invalid("备份文字长度异常或超过限制")
            }
            textBytes += size
            return size
        }

        fun imageSize(size: Long): Long {
            if (size !in 1L..MAX_PHOTO_BYTES || imageBytes + size > MAX_TOTAL_BYTES) {
                invalid("备份原图大小异常，单张上限为 256 MiB，总计上限为 8 GiB")
            }
            imageBytes += size
            return size
        }
    }

    private fun invalid(message: String): Nothing = throw IOException(message)
}
