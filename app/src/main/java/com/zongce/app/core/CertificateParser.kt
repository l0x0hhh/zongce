// 只从证书文字中提取可核对的候选值，日期不完整、信息冲突或缺少依据时留空。
package com.zongce.app.core

import com.zongce.app.data.ROLE_GROUPS
import com.zongce.app.data.Wuyu
import java.text.Normalizer
import java.time.LocalDate

internal data class CertificateFields(
    val awardName: String = "",
    val awardDate: String = "",
    val wuyu: String = "",
    val level: String = "",
    val grade: String = "",
    val issuer: String = "",
    val role: String = ""
)

internal object CertificateParser {
    private const val NAME = "获奖名称|奖项名称|竞赛名称|赛事名称|比赛名称|项目名称|活动名称|荣誉名称|获奖项目|奖项"
    private const val DATE = "获奖日期|获奖时间|授奖日期|获奖日"
    private const val ISSUER = "发证或主办单位|颁发单位|颁奖单位|发证单位|主办单位|授予单位|主办方|颁发机构|发证机构"
    private const val LEVEL = "获奖级别|奖项级别|竞赛级别|赛事级别|级别"
    private const val ROLE = "本人角色或排名|本人角色|项目角色|角色|本人身份"
    private const val GRADE = "获奖等级或名次|获奖等级|奖项等级|获奖名次|等级|名次"
    private const val CATEGORY = "五育归属|所属五育|五育"
    private const val OTHER = "姓名|获奖者|学号|编号|证书编号|发证日期|颁发日期|出生日期|有效期|指导老师"
    private const val LABELS = "$NAME|$DATE|$ISSUER|$LEVEL|$ROLE|$GRADE|$CATEGORY|$OTHER"
    private val datePrefix = Regex("($DATE)(?=[0-9〇○零一二])")
    private val spacedLabel = Regex("""^($LABELS)\s+(?=[^:\s])""")
    private val fieldBreak = Regex("($LABELS):")
    private val field = Regex("^($LABELS)(?::|$)(.*)$")
    private val whitespace = Regex("""[\s\u00a0\u200b\ufeff]+""")
    private val gradePattern = Regex(
        """(?:特等|[一二三四五12345]等|优秀|优胜|鼓励|金|银|铜)奖|第(?:[一二三四五六七八九十]{1,3}|\d{1,3})名|[冠亚季]军|[金银铜]牌"""
    )
    private val event = Regex("竞赛|大赛|比赛|联赛|挑战赛|运动会|锦标赛|艺术节|文化节|志愿服务|劳动实践|文艺汇演|技能赛")
    private val narrative = Regex(
        """(?:在|参加)([^:。!;,]{2,80}?)(?:中|上)?[,]?(?:荣获|获得|获评|取得|摘得|被评为|获)"""
    )
    private val honor = Regex("""(?:被评为|获评|被授予|荣获)[“「]?([^:。!;,]{2,48}?)[”」]?(?:荣誉称号|称号)""")
    private val generic = Regex("^(?:荣誉|获奖|奖励|参赛|比赛|结业|毕业|资格)?证书$|^(?:特发此证|特此证明|以资鼓励|奖状)$")
    private val nameNoise = Regex("姓名|编号|学号|同学|特发此证|获奖者|先生|女士|[:;]")
    private val dateContinuation = Regex("""^[0-9〇零一二三四五六七八九十]{1,3}[月日号]""")
    private val organization = Regex("""^[\u4e00-\u9fffA-Za-z]{2,48}(?:大学|学院|委员会|组委会|协会|教育厅|教育局)$""")
    private val categoryHints = mapOf(
        Wuyu.DE to Regex("志愿服务|志愿者|公益服务|道德模范"),
        Wuyu.ZHI to Regex("数学建模|数学竞赛|程序设计|电子设计|物理竞赛|化学竞赛|学科竞赛|科技创新"),
        Wuyu.TI to Regex("运动会|田径|篮球赛|足球赛|羽毛球赛|游泳比赛|乒乓球赛|体育竞赛"),
        Wuyu.MEI to Regex("文艺|艺术节|舞蹈|声乐|合唱|书法|绘画|美术|器乐|歌唱比赛"),
        Wuyu.LAO to Regex("劳动实践|劳动教育|劳动技能|劳动竞赛")
    )
    private val levels = mapOf(
        "国际级" to Regex("国际级|世界级|国际总决赛"),
        "国家级" to Regex("国家级|全国级|全国总决赛|全国决赛|(?:国家|全国)(?=[一二三特]等奖)"),
        "省级" to Regex("省级|省部级|省赛|省决赛"),
        "市级" to Regex("市级|市赛|市决赛"),
        "校级" to Regex("校级|校赛|校内赛"),
        "院（系）级" to Regex("""院\(系\)级|院系级|院级|系级|院赛""")
    )
    private val roleNames = buildMap {
        for (role in ROLE_GROUPS.flatMap { it.second }) {
            put(role.substringBefore('（'), role)
            put(Normalizer.normalize(role, Normalizer.Form.NFKC), role)
        }
    }

    fun parse(text: String): CertificateFields {
        val fragments = Normalizer.normalize(text, Normalizer.Form.NFKC)
            .lineSequence()
            .map { line ->
                line.trim().replace(spacedLabel) { it.groupValues[1] + ":" }
                    .replace(whitespace, "")
                    .replace(datePrefix) { it.value + ":" }
                    .replace(fieldBreak) { "\n" + it.value }
            }
            .flatMap { it.lineSequence() }
            .map { it.trim(',', ';', '。') }
            .filter { it.isNotBlank() }
            .toList()
        // OCR 经常将一行标签、正文或年月日拆成多行，只合并能确认是续行的片段。
        val lines = mutableListOf<String>()
        for (fragment in fragments) {
            val previous = lines.lastOrNull().orEmpty()
            if ((previous.endsWith('年') || previous.endsWith('月')) && dateContinuation.containsMatchIn(fragment)) {
                lines[lines.lastIndex] = previous + fragment
            } else {
                lines.add(fragment)
            }
        }
        val fields = lines.mapIndexedNotNull { index, line ->
            val match = field.matchEntire(line) ?: return@mapIndexedNotNull null
            val key = match.groupValues[1]
            var value = match.groupValues[2]
            val valueIndex = if (value.isBlank()) index + 1 else index
            if (value.isBlank()) value = lines.getOrNull(valueIndex)?.takeUnless { field.matches(it) }.orEmpty()
            val next = lines.getOrNull(valueIndex + 1).orEmpty()
            if (key in NAME.split('|') && !event.containsMatchIn(value) &&
                event.containsMatchIn(next) && ':' !in next && !next.startsWith("在")
            ) value += next
            key to value
        }
        fun values(labels: String): List<String> {
            val keys = labels.split('|')
            return fields.filter { it.first in keys }.map { it.second }
        }

        val body = lines.joinToString("")
        val name = awardName(lines, body, values(NAME))
        val explicitCategory = values(CATEGORY)
        val explicitLevel = values(LEVEL)
        val gradeText = values(GRADE).ifEmpty { lines }.joinToString("")
        val issuerText = values(ISSUER).ifEmpty { lines.filter { organization.matches(it) } }
        return CertificateFields(
            awardName = name,
            awardDate = awardDate(lines, values(DATE)),
            wuyu = if (explicitCategory.isEmpty()) infer(categoryHints, name)
                else explicitCategory.filter { it in Wuyu.ALL }.unique(),
            level = if (explicitLevel.isEmpty()) infer(levels, body)
                else infer(levels, explicitLevel.joinToString(" ")),
            grade = gradePattern.findAll(gradeText).map { it.value }.toList().unique(),
            issuer = issuerText.map { it.removeSuffix("(盖章)") }
                .filter { it.length in 3..64 && ':' !in it && !generic.matches(it) && !it.endsWith("同学") }
                .unique(),
            role = values(ROLE).mapNotNull { roleNames[it] }.unique()
        )
    }

    private fun infer(hints: Map<String, Regex>, source: String): String =
        hints.filterValues { it.containsMatchIn(source) }.keys.unique()

    private fun Iterable<String>.unique(): String = distinct().singleOrNull().orEmpty()

    private fun awardName(lines: List<String>, body: String, names: List<String>): String {
        val sentences = narrative.findAll(body).map { it.groupValues[1] }.filter { event.containsMatchIn(it) }.toList()
        val honors = honor.findAll(body).map { it.groupValues[1] }.toList()
        val candidates = when {
            names.isNotEmpty() -> names
            sentences.isNotEmpty() -> sentences
            honors.isNotEmpty() -> honors
            else -> lines.filter { event.containsMatchIn(it) && ':' !in it && !organization.matches(it) }
        }
        return candidates.map { raw ->
            val title = raw.substringBefore("荣获").substringBefore("获得")
                .removeSuffix("获奖证书").removeSuffix("荣誉证书")
                .trim('《', '》', '“', '”', '「', '」', '"', '。')
            val grade = gradePattern.find(title)
            if (grade != null && grade.range.last == title.lastIndex && event.containsMatchIn(title)) {
                title.removeSuffix(grade.value)
            } else title
        }.filter {
            it.length in 3..80 && !generic.matches(it) && !gradePattern.matches(it) &&
                !nameNoise.containsMatchIn(it) &&
                it.any(Char::isLetter)
        }.unique()
    }

    private val date = Regex(
        """([0-9〇零○O一二三四五六七八九]{4})年([0-9〇零一二三四五六七八九十]{1,3})月([0-9〇零一二三四五六七八九十]{1,3})[日号]""" +
            """|(?<!\d)(\d{4})[-./](\d{1,2})[-./](\d{1,2})(?!\d)"""
    )
    private val dateRange = Regex("""(?:至|到|~|—|-)\d{1,4}[年./月日-]""")
    private val dateNoise = Regex("日期|时间|生日|出生|学号|编号|有效期|签发|发证|颁发|打印|查询")

    private fun awardDate(lines: List<String>, explicit: List<String>): String {
        // 获奖日期有标注时不回退到其他日期，尤其不能把证书有效期或发证日当成获奖日。
        val sources = explicit.ifEmpty {
            lines.filterIndexed { index, line ->
                val previous = lines.getOrNull(index - 1).orEmpty().removeSuffix(":")
                ':' !in line && !dateNoise.containsMatchIn(line) &&
                    !previous.endsWith("日期") && !previous.endsWith("时间") &&
                    !previous.endsWith("有效期") && !previous.endsWith("编号")
            }
        }
        val dates = mutableSetOf<String>()
        for (line in sources) {
            if (explicit.isNotEmpty() && !date.containsMatchIn(line)) return ""
            for (match in date.findAll(line)) {
                if (dateRange.containsMatchIn(line.substring(match.range.last + 1))) return ""
                val first = if (match.groupValues[1].isNotEmpty()) 1 else 4
                val year = number(match.groupValues[first]) ?: return ""
                val month = number(match.groupValues[first + 1]) ?: return ""
                val day = number(match.groupValues[first + 2]) ?: return ""
                if (year !in 1900..2100) return ""
                val value = runCatching { LocalDate.of(year, month, day).toString() }.getOrNull() ?: return ""
                dates.add(value)
            }
        }
        return dates.singleOrNull().orEmpty()
    }

    private fun number(text: String): Int? {
        val digits = text.map { char ->
            val value = "零一二三四五六七八九".indexOf(char)
            when {
                char in "〇○O" -> '0'
                value >= 0 -> '0' + value
                else -> char
            }
        }.joinToString("")
        if ('十' !in digits) return digits.toIntOrNull()
        val tens = digits.substringBefore('十').ifEmpty { "1" }.toIntOrNull() ?: return null
        val units = digits.substringAfter('十').ifEmpty { "0" }.toIntOrNull() ?: return null
        return tens * 10 + units
    }
}
