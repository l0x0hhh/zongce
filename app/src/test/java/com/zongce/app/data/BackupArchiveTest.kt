// 验证跨学年备份、原图摘要、损坏拦截、容量限制及取消后的临时文件清理。
package com.zongce.app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private val record = AwardRecord(
        id = 1, wuyu = "智育", awardName = "数学竞赛", awardDate = "2025-10-01",
        level = "国家级", grade = "一等奖", role = "第一作者", issuer = "学校",
        note = "私人备注\n第二行 🏅", createdAt = 1_700_000_000_123L, updatedAt = 1_700_000_456_789L
    )
    private val items = listOf(
        RecordWithPhotos(record, listOf(
            AwardPhoto(1, 1, "shared.heic", "2025-10-02"),
            AwardPhoto(2, 1, "sheet_2.png", "")
        )),
        RecordWithPhotos(
            record.copy(id = 2, wuyu = "德育", awardDate = "2024-09-01"),
            listOf(AwardPhoto(3, 2, "shared.heic", "2024-09-05"))
        ),
        RecordWithPhotos(record.copy(id = 3, grade = "", note = ""), emptyList())
    )

    private fun source(name: String) = File(folder.root, name)
    private fun files() = folder.root.listFiles()!!.toSet()

    private fun write(records: List<RecordWithPhotos> = items): ByteArray {
        val output = ByteArrayOutputStream()
        BackupArchive.write(output, records, ::source)
        return output.toByteArray()
    }

    private fun sample(): ByteArray {
        source("shared.heic").writeText("first-photo-content")
        source("sheet_2.png").writeText("second-photo-content")
        return write()
    }

    private fun assertRejected(bytes: ByteArray): IOException {
        val originals = files()
        val failure = assertThrows(IOException::class.java) {
            BackupArchive.read(bytes.inputStream(), folder.root)
        }
        assertEquals("校验异常不能留下本次暂存文件或删除其他文件", originals, files())
        return failure
    }

    @Test
    fun roundTripKeepsFieldsAndOriginalsAndStoresSharedContentOnce() {
        val image = ByteArray(2 * 1024 * 1024 + 19) { (it % 251).toByte() }
        source("shared.heic").writeBytes(image)
        source("sheet_2.png").writeText("png")
        folder.newFile("jicun-other.stage")
        val originals = files()
        val expected = items + RecordWithPhotos(
            record.copy(id = 4, note = "长备注".repeat(10_000)), emptyList()
        )
        val output = ByteArrayOutputStream()
        val requests = mutableListOf<String>()
        BackupArchive.write(output, expected) {
            requests.add(it)
            source(it)
        }
        assertEquals(listOf("shared.heic", "sheet_2.png"), requests)
        assertTrue(output.size() < image.size * 2)

        val staged = BackupArchive.read(output.toByteArray().inputStream(), folder.root)
        val held = staged.photoFile("shared.heic")
        staged.use {
            assertEquals(expected, it.items)
            assertEquals(originals.size + 2, files().size)
            assertArrayEquals(image, held.readBytes())
            assertEquals("png", it.photoFile("sheet_2.png").readText())
            val expectedDigest = MessageDigest.getInstance("SHA-256")
                .digest(image).joinToString("") { byte -> "%02x".format(byte) }
            assertEquals(expectedDigest, it.photoDigest("shared.heic"))
            assertEquals(
                "8f8cbb7dcf46e0bc7d53265749a6c17d116093a6ba95e442764060c76fd4a86c",
                it.photoDigest("sheet_2.png")
            )
            assertThrows(IOException::class.java) { staged.photoFile("../shared.heic") }
        }
        staged.close()
        assertFalse(held.exists())
        assertEquals(originals, files())
    }

    @Test
    fun cancellationDuringSecondImageRemovesAllStagedFilesAndPreservesOriginals() {
        val size = 3 * 64 * 1024 + 13
        source("shared.heic").writeText("first")
        source("sheet_2.png").writeBytes(ByteArray(size))
        folder.newFile("jicun-other.stage")
        val originals = files()
        val input = write().inputStream()
        assertThrows(CancellationException::class.java) {
            BackupArchive.read(input, folder.root) {
                val staged = files() - originals
                if (staged.size == 2 && staged.any { it.length() in 65_536L until size.toLong() }) {
                    throw CancellationException("用户取消")
                }
            }
        }
        assertEquals(originals, files())
    }

    @Test
    fun writerRefusesMissingEmptyOrMisattributedPhotosAndDuplicateIds() {
        assertThrows(IOException::class.java) { write() }
        folder.newFile("shared.heic")
        assertThrows(IOException::class.java) { write() }
        sample()
        val wrong = items.first().copy(photos = listOf(AwardPhoto(4, 2, "shared.heic")))
        assertThrows(IOException::class.java) { write(listOf(wrong)) }
        assertThrows(IOException::class.java) { write(items + items.first()) }
        val duplicate = items[1].copy(photos = listOf(AwardPhoto(1, 2, "shared.heic")))
        assertThrows(IOException::class.java) { write(listOf(items.first(), duplicate)) }
    }

    @Test
    fun digestCoversMetadataAndBothImagesAndRejectsTrailingData() {
        val bytes = sample()
        for (marker in listOf("2025-10-01", "first-photo-content", "second-photo-content")) {
            val damaged = bytes.clone()
            damaged[bytes.offset(marker)] = 'X'.code.toByte()
            assertTrue(assertRejected(damaged).message!!.contains("校验失败"))
        }
        assertRejected(bytes + 0.toByte())
        assertRejected(bytes.copyOf(bytes.size - 1))
        assertRejected(bytes.copyOf(bytes.offset("second-photo-content") + 2))
    }

    @Test
    fun rejectsForeignSignaturesUnknownVersionsAndInvalidCountsBeforeAllocation() {
        assertRejected("not a jicun backup".toByteArray())
        val bytes = sample()
        // v1 文件头由 8 字节标识、4 字节版本、4 字节记录数和第一条记录的 8 字节 ID 组成。
        for ((offset, invalid) in listOf(8 to 9, 12 to -1, 12 to Int.MAX_VALUE, 24 to Int.MAX_VALUE)) {
            val changed = bytes.clone()
            ByteBuffer.wrap(changed).putInt(offset, invalid)
            assertRejected(changed)
        }
        val sizeOffset = bytes.offset("first-photo-content") - Long.SIZE_BYTES
        val tooLarge = bytes.clone()
        ByteBuffer.wrap(tooLarge).putLong(sizeOffset, Long.MAX_VALUE)
        assertTrue(assertRejected(tooLarge).message!!.contains("大小异常"))
        val noPhotos = bytes.clone()
        ByteBuffer.wrap(noPhotos).putInt(sizeOffset - Int.SIZE_BYTES, 0)
        assertTrue(assertRejected(noPhotos).message!!.contains("数量与清单不一致"))
    }

    @Test
    fun rejectsTraversalEvenIfChecksumHasBeenRecomputed() {
        val bytes = sample()
        "../bad.heic".toByteArray().copyInto(bytes, bytes.offset("shared.heic"))
        val digest = MessageDigest.getInstance("SHA-256")
        val checksumOffset = bytes.size - digest.digestLength
        digest.update(bytes, 0, checksumOffset)
        digest.digest().copyInto(bytes, checksumOffset)
        assertTrue(assertRejected(bytes).message!!.contains("名称异常"))
    }

    private fun ByteArray.offset(marker: String): Int =
        toString(Charsets.ISO_8859_1).indexOf(marker).also { check(it >= 0) }
}
