// 手动输入和识别建议分开保存，手动清空也视为编辑，换图或撤销只移除建议。
package com.zongce.app.core

import com.zongce.app.data.AwardRecord
import java.io.Serializable

internal enum class EntryField(val label: String) {
    NAME("名称"), DATE("日期"), CATEGORY("五育"), LEVEL("级别"), GRADE("等级"), ISSUER("单位"), ROLE("角色")
}

private fun CertificateFields.values() = mapOf(
    EntryField.NAME to awardName,
    EntryField.DATE to awardDate,
    EntryField.CATEGORY to wuyu,
    EntryField.LEVEL to level,
    EntryField.GRADE to grade,
    EntryField.ISSUER to issuer,
    EntryField.ROLE to role
).filterValues { it.isNotBlank() }

internal data class CertificateDraft(
    private val manual: Map<EntryField, String> = emptyMap(),
    val suggestions: Map<EntryField, String> = emptyMap()
) : Serializable {
    operator fun get(field: EntryField): String = manual[field] ?: suggestions[field].orEmpty()

    fun edit(field: EntryField, value: String) =
        copy(manual = manual + (field to value), suggestions = suggestions - field)

    fun suggest(fields: CertificateFields) = copy(suggestions = fields.values() - manual.keys)

    fun undo() = copy(suggestions = emptyMap())

    companion object {
        fun from(record: AwardRecord?): CertificateDraft {
            if (record == null) return CertificateDraft()
            val saved = with(record) { CertificateFields(awardName, awardDate, wuyu, level, grade, issuer, role) }
            return CertificateDraft(saved.values())
        }
    }
}
