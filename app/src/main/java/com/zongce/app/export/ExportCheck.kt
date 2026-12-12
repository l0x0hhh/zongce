// 记录数、照片数、检查与打包共用同一份学年范围，日期有误的记录保留给用户修正。
package com.zongce.app.export

import com.zongce.app.core.AcademicYear
import com.zongce.app.data.RecordWithPhotos

object ExportCheck {
    enum class Level { BLOCK, WARN }

    data class Issue(
        val level: Level,
        val recordId: Long,
        val message: String
    )

    @ConsistentCopyVisibility
    data class Scope internal constructor(
        val targetYear: String,
        val items: List<RecordWithPhotos>,
        val excludedCount: Int
    ) {
        val photoCount = items.sumOf { it.photos.size }
    }

    // 导出只排除可明确归到其他学年的记录。空日期与无效日期必须留下来阻止漏报。
    private fun isTarget(item: RecordWithPhotos, targetYear: String): Boolean {
        val date = item.record.awardDate
        if (date.isBlank()) return true
        val year = runCatching { AcademicYear.labelForDate(date) }.getOrNull()
        return year == null || year == targetYear
    }

    fun targetItems(items: List<RecordWithPhotos>, targetYear: String): List<RecordWithPhotos> =
        items.filter { isTarget(it, targetYear) }

    fun excludedCount(items: List<RecordWithPhotos>, targetYear: String): Int =
        items.count { !isTarget(it, targetYear) }

    fun scope(items: List<RecordWithPhotos>, targetYear: String): Scope {
        val selected = targetItems(items, targetYear)
        return Scope(targetYear, selected, items.size - selected.size)
    }

    fun run(
        items: List<RecordWithPhotos>,
        targetYear: String,
        photoExists: (String) -> Boolean = { true }
    ): List<Issue> = run(scope(items, targetYear), photoExists)

    fun run(scope: Scope, photoExists: (String) -> Boolean): List<Issue> {
        if (scope.items.isEmpty()) {
            val message = if (scope.excludedCount > 0) {
                "${scope.targetYear} 学年没有记录，请选择其他学年"
            } else {
                "还没有记录，请先添加一份证明材料"
            }
            return listOf(Issue(Level.BLOCK, 0L, message))
        }

        val issues = mutableListOf<Issue>()
        val boundaryWarnings = mutableListOf<Issue>()
        val files = mutableMapOf<String, Boolean>()
        var incomplete = 0
        for (item in scope.items) {
            val r = item.record
            val title = r.awardName.ifBlank { "记录 ${r.id}" }
            fun block(message: String) {
                issues += Issue(Level.BLOCK, r.id, "$title · $message")
            }

            if (r.awardName.isBlank()) block("请填写获奖名称")
            if (r.awardDate.isBlank()) {
                block("请填写获奖时间")
            } else {
                val check = AcademicYear.check(r.awardDate)
                when (check.status) {
                    AcademicYear.Status.OUT_OF_RANGE -> block(check.message)
                    AcademicYear.Status.BOUNDARY -> boundaryWarnings += Issue(
                        Level.WARN, r.id, "$title · ${r.awardDate} 是学年边界日，请核对获奖时间"
                    )
                    AcademicYear.Status.OK -> Unit
                }
            }
            if (r.wuyu.isBlank()) block("请选择五育归属")
            if (item.photos.isEmpty()) block("请添加证明材料照片")
            item.photos.forEachIndexed { index, photo ->
                // 多条记录可共用同一个文件。只查一次磁盘，仍为每条受影响的记录保留编辑入口。
                if (!files.getOrPut(photo.fileName) { photoExists(photo.fileName) }) {
                    block("第 ${index + 1} 张照片文件缺失，请移除后重新添加")
                }
            }
            if (r.missingFields().isNotEmpty()) incomplete++
        }

        if (incomplete > 0) {
            issues += Issue(
                Level.WARN, 0L,
                "$incomplete 条记录缺少级别、等级或角色，清单会标记为「待补充」"
            )
        }
        issues += boundaryWarnings
        if (scope.excludedCount > 0) {
            issues += Issue(
                Level.WARN, 0L,
                "另有 ${scope.excludedCount} 条记录属于其他学年，未计入本次导出"
            )
        }
        return issues
    }

    fun blocks(issues: List<Issue>): Boolean = issues.any { it.level == Level.BLOCK }
}
