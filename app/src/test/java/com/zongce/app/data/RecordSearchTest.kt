// 验证搜索范围、组合筛选、顺序和清空后的恢复。
package com.zongce.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordSearchTest {
    private val first = AwardRecord(
        id = 1L, wuyu = "智育", awardName = "ACM 竞赛", issuer = "校团委",
        awardDate = "2025-10-01", note = "秋季赛"
    )
    private val records = listOf(
        first,
        first.copy(id = 2L, wuyu = "德育", awardName = "志愿服务", note = ""),
        first.copy(id = 3L, grade = "一等奖", level = "校级", role = "第一作者")
    ).map { RecordWithPhotos(it, emptyList()) }
    private val search = RecordSearch(records)

    @Test
    fun termsCanMatchDifferentFields() {
        assertEquals(listOf(3L, 1L), search.find("  acm　团委  秋季 ", null, false).map { it.record.id })
        assertEquals(3L, search.find("2025-10 一等 作者", "智育", false).single().record.id)
        assertEquals(emptyList<RecordWithPhotos>(), search.find("acm 志愿", null, false))
    }

    @Test
    fun filtersIntersectWithoutChangingSourceOrder() {
        assertEquals(2, search.incompleteCount)
        assertEquals(1L, search.find("校团委", "智育", true).single().record.id)
        assertEquals(2L, search.find("", "德育", true).single().record.id)
        assertEquals(records.reversed(), search.find(" ", null, false))
        assertEquals(1L, records.first().record.id)
    }
}
