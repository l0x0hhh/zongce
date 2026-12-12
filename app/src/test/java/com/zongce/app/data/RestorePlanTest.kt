// 验证备份按字段、原图和份数合并，恢复时重新分配主键并保留原始时间。
package com.zongce.app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestorePlanTest {
    @get:Rule val folder = TemporaryFolder()

    private fun item(
        id: Long,
        files: List<String> = listOf("proof.heic"),
        note: String = "个人备注",
        takenAt: String = "2025-12-16"
    ) = RecordWithPhotos(
        AwardRecord(
            id = id, wuyu = "智育", awardName = "校赛", awardDate = "2025-12-15",
            level = "校级", grade = "一等奖", role = "第一作者", issuer = "学院",
            note = note, createdAt = 1000L + id, updatedAt = 2000L + id
        ),
        files.mapIndexed { index, name -> AwardPhoto(id * 10 + index, id, name, takenAt) }
    )

    private fun localFile(name: String) = File(folder.root, name)

    private fun archive(vararg records: RecordWithPhotos): StagedBackup {
        val output = ByteArrayOutputStream()
        BackupArchive.write(output, records.toList()) { name ->
            File(folder.root, "source-$name").apply { writeText("备份内容-$name") }
        }
        return BackupArchive.read(output.toByteArray().inputStream(), folder.root)
    }

    @Test
    fun sameFieldsRequireMatchingImageBytesButNotIdsTimestampsOrFileNames() {
        val backup = item(1)
        archive(backup).use { staged ->
            val local = item(42)
            fun plan(record: RecordWithPhotos) =
                RestorePlan.additions(listOf(record), staged, photoFile = ::localFile)
            assertEquals(listOf(backup), plan(local))
            localFile("proof.heic").writeText("本机内容-proof.heic")
            assertEquals(listOf(backup), plan(local))
            staged.photoFile("proof.heic").copyTo(localFile("renamed.heic"))
            assertTrue(plan(item(42, listOf("renamed.heic"))).isEmpty())
        }
    }

    @Test
    fun noteDifferencesKeepBothRecordsWithoutReadingUnrelatedPhotos() {
        val backup = item(1, note = "备份备注")
        archive(backup).use { staged ->
            val local = listOf(item(1, note = "本机备注"))
            val additions = RestorePlan.additions(local, staged) { error("不同备注无需读取照片") }
            assertEquals(listOf(backup), additions)
        }
    }

    @Test
    fun photoOrderCountAndTakenAtArePreserved() {
        val files = listOf("front.png", "back.jpg")
        val backup = item(1, files)
        archive(backup).use { staged ->
            files.forEach { staged.photoFile(it).copyTo(localFile(it)) }
            val local = listOf(
                item(2, files.reversed()),
                item(3, files.take(1)),
                item(4, files, takenAt = "2025-12-17")
            )
            assertEquals(listOf(backup), RestorePlan.additions(local, staged, photoFile = ::localFile))
            assertTrue(RestorePlan.additions(local + item(5, files), staged, photoFile = ::localFile).isEmpty())
        }
    }

    @Test
    fun preservesBackupMultiplicityAndReadsSharedLocalImageOnlyOnce() {
        archive(item(1), item(2), item(3)).use { staged ->
            staged.photoFile("proof.heic").copyTo(localFile("proof.heic"))
            var reads = 0
            val two = listOf(item(40), item(41))
            val additions = RestorePlan.additions(two, staged) {
                reads++
                localFile(it)
            }
            assertEquals(1, reads)
            assertEquals(listOf(item(3)), additions)
            val four = two + listOf(item(42), item(43))
            assertTrue(RestorePlan.additions(four, staged, photoFile = ::localFile).isEmpty())
        }
    }

    @Test
    fun mergeAssignsNewIdsPreservesLocalDataAndAddsNothingOnSecondPreview() = runBlocking {
        val local = item(1, note = "本机原有记录")
        val dao = InsertOnlyDao(local)
        val first = item(1, listOf("proof.heic", "extra.png"))
        val second = item(2)
        val noPhoto = item(3, emptyList())
        archive(first, second, noPhoto).use { staged ->
            val names = mapOf("proof.heic" to "local_2.heic", "extra.png" to "local.png")
            for ((old, new) in names) staged.photoFile(old).copyTo(localFile(new))
            fun preview() = RestorePlan.additions(dao.snapshot(), staged, photoFile = ::localFile)
            dao.restoreRecords(preview(), names)

            val restored = dao.snapshot()
            assertEquals(local, restored.first())
            assertEquals(4, restored.size)
            for ((source, copy) in staged.items.zip(restored.drop(1))) {
                assertNotEquals(source.record.id, copy.record.id)
                assertEquals(source.record.copy(id = copy.record.id), copy.record)
                assertEquals(source.photos.size, copy.photos.size)
                for ((before, after) in source.photos.zip(copy.photos)) {
                    assertNotEquals(before.id, after.id)
                    assertEquals(before.copy(
                        id = after.id, recordId = copy.record.id, fileName = names.getValue(before.fileName)
                    ), after)
                }
            }
            val secondPreview = preview()
            assertTrue(secondPreview.isEmpty())
            dao.restoreRecords(secondPreview, names)
            assertEquals(restored, dao.snapshot())
        }
    }

    @Test
    fun cancellationStopsDigestingLocalPhotos() {
        archive(item(1)).use { staged ->
            localFile("proof.heic").writeBytes(ByteArray(200_000))
            var checks = 0
            assertThrows(CancellationException::class.java) {
                RestorePlan.additions(listOf(item(2)), staged, checkCancelled = {
                    if (++checks == 3) throw CancellationException("取消预览")
                }, photoFile = ::localFile)
            }
        }
    }

    // 直接执行 DAO 的 restoreRecords 实现，替身只模拟自增主键，禁止更新或删除本地行。
    private class InsertOnlyDao(existing: RecordWithPhotos) : AwardDao {
        private val records = mutableListOf(existing.record)
        private val photos = existing.photos.toMutableList()

        fun snapshot() = records.map { row ->
            RecordWithPhotos(row, photos.filter { it.recordId == row.id })
        }

        override suspend fun insertRecord(record: AwardRecord): Long {
            assertEquals(0L, record.id)
            val id = records.size + 100L
            records += record.copy(id = id)
            return id
        }

        override suspend fun insertPhotos(photos: List<AwardPhoto>) {
            for (photo in photos) {
                assertEquals(0L, photo.id)
                this.photos += photo.copy(id = this.photos.size + 1000L)
            }
        }

        override suspend fun updateRecord(record: AwardRecord) = error("不能覆盖本机记录")
        override suspend fun deletePhotos(recordId: Long, ids: List<Long>) = error("不能移除本机照片")
        override suspend fun deletePhotosOfRecords(recordIds: List<Long>) = error("不能删除本机照片")
        override suspend fun deleteRecordsByIds(recordIds: List<Long>) = error("不能删除本机记录")
        override fun allWithPhotos(): Flow<List<RecordWithPhotos>> = error("不应读取全部记录")
        override suspend fun byId(id: Long): RecordWithPhotos? = error("不应读取本机记录")
        override suspend fun awardDates(): List<String> = error("不应查询全部日期")
        override suspend fun photoReferenceCount(fileName: String): Int = error("不应删除原图")
    }
}
