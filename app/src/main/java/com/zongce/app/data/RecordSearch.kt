// 对一次数据库快照预计算待补充状态，搜索、五育和待补充筛选可以同时使用。
package com.zongce.app.data

internal class RecordSearch(items: List<RecordWithPhotos>) {
    // DAO 按获奖时间和 id 升序返回，列表优先显示最近的证书。
    private val recent = items.asReversed()
    private val incomplete = recent.filter { it.record.missingFields().isNotEmpty() }
    val incompleteCount = incomplete.size

    fun find(query: String, category: String?, onlyIncomplete: Boolean): List<RecordWithPhotos> {
        val candidates = if (onlyIncomplete) incomplete else recent
        val terms = query.trim().split(whitespace).filter { it.isNotBlank() }
        if (category == null && terms.isEmpty()) return candidates
        return candidates.filter { (record, _) ->
            (category == null || record.wuyu == category) && terms.all { record.matches(it) }
        }
    }

    private fun AwardRecord.matches(term: String): Boolean =
        awardName.contains(term, true) || issuer.contains(term, true) ||
            awardDate.contains(term) || grade.contains(term, true) ||
            level.contains(term, true) || role.contains(term, true) ||
            note.contains(term, true) || wuyu.contains(term)

    private companion object {
        val whitespace = Regex("[\\s　]+")
    }
}
