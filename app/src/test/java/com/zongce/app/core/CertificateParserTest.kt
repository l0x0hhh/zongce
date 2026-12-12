// 验证中文证书的自由文本、跨行字段、数字日期及不能可靠判断时的留空策略。
package com.zongce.app.core

import com.zongce.app.data.LEVEL_OPTIONS
import com.zongce.app.data.ROLE_GROUPS
import org.junit.Assert.assertEquals
import org.junit.Test

class CertificateParserTest {
    @Test
    fun extractsEventFromNarrativeWithoutInferringAwardLevelFromEventName() {
        val text = """
            荣誉证书
            张同学：
            在全国大学生数学建模竞赛中荣获一等奖
            主办单位：暨南大学
            获奖日期：2025年10月18日
        """.trimIndent()

        assertEquals(
            CertificateFields(
                awardName = "全国大学生数学建模竞赛",
                awardDate = "2025-10-18",
                wuyu = "智育",
                grade = "一等奖",
                issuer = "暨南大学"
            ),
            CertificateParser.parse(text)
        )
    }

    @Test
    fun acceptsFullWidthSpacedAndWrappedFields() {
        val text = """
            获 奖 名 称 ：
            第 五 届 大 学 生
            数 学 建 模 大 赛
            获 奖 级 别：省级　获 奖 等 级：第２名
            本人角色：主要成员（第二、三）
            获 奖 时 间：２０２４ 年
            ２ 月
            ２９ 日
            颁发单位：
            暨南大学（盖章）
        """.trimIndent()
        assertEquals(
            CertificateFields(
                awardName = "第五届大学生数学建模大赛",
                awardDate = "2024-02-29",
                wuyu = "智育",
                level = "省级",
                grade = "第2名",
                issuer = "暨南大学",
                role = "主要成员（第二、三）"
            ),
            CertificateParser.parse(text)
        )
    }

    @Test
    fun favorsExplicitAwardDateOverOtherDates() {
        val text = """
            出生日期：2005-04-06
            颁发日期：2025-09-02
            获奖日期：二〇二五年八月三十一日
            2025.09.03
        """.trimIndent()
        assertEquals("2025-08-31", CertificateParser.parse(text).awardDate)
    }

    @Test
    fun parsesCalendarDatesWithChineseDigitsOrSeparators() {
        val samples = mapOf(
            "二零二五年十二月二十日" to "2025-12-20",
            "二○二五年十月一日" to "2025-10-01",
            "２０２５／９／１" to "2025-09-01",
            "2025.11.08" to "2025-11-08",
            "获奖时间 2025-8-7" to "2025-08-07",
            "获奖日期2025年9月10日" to "2025-09-10",
            "获奖日期：2025-08-31\n获奖时间：2025年8月31日" to "2025-08-31"
        )
        samples.forEach { (input, expected) ->
            assertEquals(input, expected, CertificateParser.parse(input).awardDate)
        }
    }

    @Test
    fun skipsIncompleteInvalidUnrelatedAndConflictingDates() {
        listOf(
            "2025年9月",
            "获奖日期：2025年2月29日",
            "获奖时间：2025年8月\n2025-09-01",
            "2025-09-01\n2025-09-02",
            "获奖时间：2025年5月1日至3日",
            "获奖日期：2025-09-01，2025-09-02",
            "获奖日期：2025年8月\n获奖时间：2025-09-01",
            "获奖日期：2025-08-31\n获奖时间：2025-09-01",
            "出生日期：2005-09-01\n有效期：2030年12月31日",
            "颁发日期：\n2025年5月1日",
            "编号：2025-10-18",
            "证书编号：2025101801"
        ).forEach { assertEquals(it, "", CertificateParser.parse(it).awardDate) }
    }

    @Test
    fun ignoresRecipientSerialNumberAndGenericHeaders() {
        val text = "荣誉证书\n姓名：王小明\n张同学：\n证书编号：JNU-20251018\n特发此证，以资鼓励"
        assertEquals(CertificateFields(), CertificateParser.parse(text))
        assertEquals(CertificateFields(), CertificateParser.parse("   \n  "))
        assertEquals("", CertificateParser.parse("获奖名称：荣誉证书").awardName)
        assertEquals("", CertificateParser.parse("获奖名称：张同学").awardName)
    }

    @Test
    fun suggestsCategoriesOnlyWhenSpecificCuesAgree() {
        val samples = mapOf(
            "社区志愿服务活动" to "德育",
            "大学生数学建模大赛" to "智育",
            "春季田径运动会" to "体育",
            "校园文艺汇演" to "美育",
            "校园劳动实践活动" to "劳育",
            "综合类奖学金" to "",
            "运动会志愿服务" to ""
        )
        samples.forEach { (name, category) ->
            assertEquals(name, category, CertificateParser.parse("项目名称：$name").wuyu)
        }
        assertEquals("德育", CertificateParser.parse("项目名称：运动会志愿服务\n五育归属：德育").wuyu)
    }

    @Test
    fun rolesAndLevelsRoundTripThroughTheActualEntryOptions() {
        for (level in LEVEL_OPTIONS) {
            assertEquals(level, CertificateParser.parse("获奖级别：$level").level)
        }
        for (role in ROLE_GROUPS.flatMap { it.second }) {
            assertEquals(role, CertificateParser.parse("本人角色：$role").role)
        }
        assertEquals("", CertificateParser.parse("指导教师：张老师\n项目成员：李同学").role)
        assertEquals("", CertificateParser.parse("本人角色：负责人（排名第二）").role)
    }

    @Test
    fun keepsTheMedalOutOfTheEventTitle() {
        val result = CertificateParser.parse("校运动会银牌")
        assertEquals("校运动会", result.awardName)
        assertEquals("银牌", result.grade)
        assertEquals("体育", result.wuyu)
    }

    @Test
    fun conflictingEvidenceDoesNotPickTheFirstCandidate() {
        val result = CertificateParser.parse(
            "奖项名称：校园艺术节\n奖项名称：秋季运动会\n一等奖、二等奖\n校级、省级\n本人角色：第一作者\n本人角色：第二作者"
        )
        assertEquals(CertificateFields(), result)
    }

    @Test
    fun honorsCanSpanMultipleLines() {
        val result = CertificateParser.parse("李同学被评为“优秀志愿者”\n荣誉称号\n暨南大学")
        assertEquals("优秀志愿者", result.awardName)
        assertEquals("德育", result.wuyu)
        assertEquals("暨南大学", result.issuer)
    }
}
