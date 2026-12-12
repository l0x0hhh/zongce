// 录入、删除和备份共用写锁，恢复全部记录与照片关系时只提交一次。
package com.zongce.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex

/** 覆盖数据库事务外的照片导入和清理，确保备份、保存、删除各自看到一致状态。 */
internal val recordWrites = Mutex()

@Dao
interface AwardDao {

    @Transaction
    @Query("SELECT * FROM award_records ORDER BY awardDate ASC, id ASC")
    fun allWithPhotos(): Flow<List<RecordWithPhotos>>

    @Transaction
    @Query("SELECT * FROM award_records WHERE id = :id")
    suspend fun byId(id: Long): RecordWithPhotos?

    @Query("SELECT DISTINCT awardDate FROM award_records")
    suspend fun awardDates(): List<String>

    /** 在一次事务中读回原始创建时间、更新记录并增删照片关系，不在事务中读写图片。 */
    @Transaction
    suspend fun saveWithPhotos(
        record: AwardRecord,
        imported: List<Pair<String, String>>,
        removedIds: List<Long>
    ): Set<String> {
        val now = System.currentTimeMillis()
        val removed = mutableSetOf<String>()
        val id = if (record.id == 0L) {
            insertRecord(record.copy(updatedAt = now))
        } else {
            val existing = byId(record.id) ?: throw NoSuchElementException("这条记录已被删除")
            updateRecord(record.copy(createdAt = existing.record.createdAt, updatedAt = now))
            if (removedIds.isNotEmpty()) {
                // 只移除当前记录确实拥有的照片，先取得文件名，再删除关系行。
                val requested = removedIds.toSet()
                val photos = existing.photos.filter { it.id in requested }
                photos.mapTo(removed) { it.fileName }
                photos.map { it.id }.chunked(500).forEach { deletePhotos(record.id, it) }
            }
            record.id
        }
        if (imported.isNotEmpty()) {
            insertPhotos(imported.map { (fileName, takenAt) ->
                AwardPhoto(recordId = id, fileName = fileName, takenAt = takenAt)
            })
        }
        return removed
    }

    /** 本机重新分配主键，不覆盖原记录，同时保留原始创建与编辑时间。 */
    @Transaction
    suspend fun restoreRecords(items: List<RecordWithPhotos>, fileNames: Map<String, String>) {
        for ((record, photos) in items) {
            val id = insertRecord(record.copy(id = 0))
            if (photos.isNotEmpty()) {
                insertPhotos(photos.map { photo ->
                    photo.copy(id = 0, recordId = id, fileName = fileNames.getValue(photo.fileName))
                })
            }
        }
    }

    // 用默认的 ABORT，绝不能改成 REPLACE：REPLACE 在 SQLite 里是「先删旧行、再插新行」，
    // 而 award_photos 对 award_records 是 ON DELETE CASCADE —— 一旦主键撞上，
    // 会静默级联删掉该记录的全部照片，换来的"覆盖"根本不是用户想要的。
    // 新建记录 id=0 走自增主键，本就不会冲突，无需 REPLACE/IGNORE 的幂等语义。
    @Insert
    suspend fun insertRecord(record: AwardRecord): Long

    @Update
    suspend fun updateRecord(record: AwardRecord)

    @Insert
    suspend fun insertPhotos(photos: List<AwardPhoto>)

    /** 移除记录里的某几张照片（编辑页删照片），不是删除记录 —— 记录删除走下面那个事务。 */
    @Query("DELETE FROM award_photos WHERE recordId = :recordId AND id IN (:ids)")
    suspend fun deletePhotos(recordId: Long, ids: List<Long>)

    /**
     * 一次删除的全部 DB 写入：award_photos 行 + award_records 行，同一事务。
     *
     * 顺序不可颠倒：award_photos 对 award_records 是 ON DELETE CASCADE，而插入用的是
     * 默认 ABORT —— 先删父表会撞外键约束，整批失败。
     *
     * chunked(500)：SQLite 单条语句的变量数上限是 999，整学年删除很容易越过。
     * 每块各自「先 photos 后 records」，块之间由事务兜住，要么全成要么全不成。
     */
    @Transaction
    suspend fun deleteRecordsAndPhotos(recordIds: List<Long>) {
        recordIds.chunked(500).forEach { chunk ->
            deletePhotosOfRecords(chunk)
            deleteRecordsByIds(chunk)
        }
    }

    @Query("DELETE FROM award_photos WHERE recordId IN (:recordIds)")
    suspend fun deletePhotosOfRecords(recordIds: List<Long>)

    @Query("DELETE FROM award_records WHERE id IN (:recordIds)")
    suspend fun deleteRecordsByIds(recordIds: List<Long>)

    @Query("SELECT COUNT(*) FROM award_photos WHERE fileName = :fileName")
    suspend fun photoReferenceCount(fileName: String): Int
}
