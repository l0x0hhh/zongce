// 验证导入中断和保存重试的顺序，以及编辑时原始时间与跨记录照片的保护。
package com.zongce.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordSaveTest {
    private val record = AwardRecord(
        wuyu = "智育", awardName = "数学竞赛", awardDate = "2026-04-20", createdAt = 123L
    )
    private val dao = FakeDao()
    private val deleted = mutableListOf<String>()
    private val cleanupErrors = mutableListOf<Exception>()
    private val saver = RecordSave(dao, { deleted.addAll(it) }, { cleanupErrors.add(it) })

    @Test
    fun secondPhotoFailureLeavesNoRecordAndRetryCreatesOnlyOne() {
        val sources = listOf("a.jpg", "b.jpg")
        val error = assertThrows(RecordSave.ImportFailure::class.java) {
            runBlocking {
                saver.save(record, sources, emptyList()) {
                    if (it == "b.jpg") error("相册读取中断")
                    it to ""
                }
            }
        }
        assertEquals(2, error.number)
        assertTrue(dao.records.isEmpty())
        assertTrue(dao.photos.isEmpty())
        assertEquals(listOf("a.jpg"), deleted)

        runBlocking { saver.save(record, sources, emptyList()) { it to "2026-04-21" } }
        val id = dao.records.keys.single()
        assertEquals(sources, dao.photos.map { it.fileName })
        assertTrue(dao.photos.all { it.recordId == id && it.takenAt == "2026-04-21" })
    }

    @Test
    fun editPreservesCreatedAtAndOnlyCleansUpUnreferencedFiles() = runBlocking {
        val id = dao.insertRecord(record)
        val other = dao.insertRecord(record.copy(awardDate = "2025-04-20"))
        dao.insertPhotos(listOf(
            AwardPhoto(1, id, "old.jpg"),
            AwardPhoto(2, id, "still-used.jpg"),
            AwardPhoto(3, id, "shared.jpg"),
            AwardPhoto(4, other, "shared.jpg")
        ))
        saver.save(
            record.copy(id = id, awardName = "竞赛决赛", createdAt = 999L),
            listOf("still-used.jpg"),
            listOf(1L, 2L, 3L, 4L)
        ) { it to "" }
        val updated = dao.records.getValue(id)
        assertEquals(123L, updated.createdAt)
        assertEquals("竞赛决赛", updated.awardName)
        assertEquals("shared.jpg", dao.byId(other)!!.photos.single().fileName)
        assertEquals("still-used.jpg", dao.byId(id)!!.photos.single().fileName)
        assertEquals(listOf("old.jpg"), deleted)
    }

    @Test
    fun staleEditCannotCreateRecordOrDeleteSharedPhoto() {
        dao.records[1L] = record.copy(id = 1L)
        dao.photos += AwardPhoto(1, 1, "shared.jpg")
        assertThrows(NoSuchElementException::class.java) {
            runBlocking {
                saver.save(
                    record.copy(id = 99), listOf("shared.jpg", "new.jpg"), listOf(1L)
                ) { it to "" }
            }
        }
        assertEquals(listOf("new.jpg"), deleted)
        assertEquals("shared.jpg", dao.photos.single().fileName)
        assertEquals(setOf(1L), dao.records.keys)
    }

    @Test
    fun failedReferenceCheckKeepsFileAndDoesNotReportCommittedEditAsFailed() = runBlocking {
        val id = dao.insertRecord(record)
        dao.photos += AwardPhoto(1, id, "old.jpg")
        dao.failReferenceCheck = true
        saver.save(record.copy(id = id), listOf("new.jpg"), listOf(1L)) { it to "" }
        assertEquals("new.jpg", dao.photos.single().fileName)
        assertTrue(deleted.isEmpty())
        assertEquals(1, cleanupErrors.size)
    }

    // 复用 DAO 的 saveWithPhotos 默认实现，内存替身仅模拟各条 SQL，不模拟 SQLite 事务。
    private class FakeDao : AwardDao {
        val records = mutableMapOf<Long, AwardRecord>()
        val photos = mutableListOf<AwardPhoto>()
        var failReferenceCheck = false

        override suspend fun byId(id: Long) = records[id]?.let { record ->
            RecordWithPhotos(record, photos.filter { it.recordId == id })
        }

        override suspend fun insertRecord(record: AwardRecord): Long {
            val id = records.size + 1L
            records[id] = record.copy(id = id)
            return id
        }

        override suspend fun updateRecord(record: AwardRecord) {
            records[record.id] = record
        }

        override suspend fun deletePhotos(recordId: Long, ids: List<Long>) {
            photos.removeAll { it.recordId == recordId && it.id in ids }
        }

        override suspend fun insertPhotos(photos: List<AwardPhoto>) {
            this.photos.addAll(photos)
        }

        override suspend fun photoReferenceCount(fileName: String): Int {
            check(!failReferenceCheck)
            return photos.count { it.fileName == fileName }
        }

        override fun allWithPhotos(): Flow<List<RecordWithPhotos>> = error("不应查询所有记录")
        override suspend fun awardDates(): List<String> = error("不应查询全部日期")
        override suspend fun deletePhotosOfRecords(recordIds: List<Long>) = error("不应删除全部照片关系")
        override suspend fun deleteRecordsByIds(recordIds: List<Long>) = error("不应删除记录")
    }
}
