// 覆盖异步识别结果到达、换图、撤销、编辑旧记录和表单重建时的字段保护。
package com.zongce.app.core

import com.zongce.app.data.AwardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class CertificateDraftTest {
    private val read = CertificateFields(
        awardName = "大学生数学建模竞赛", awardDate = "2025-10-18", wuyu = "智育",
        level = "校级", grade = "一等奖", issuer = "暨南大学", role = "个人项目"
    )

    @Test fun lateSuggestionsRespectTypingSelectionAndExplicitClear() {
        val draft = CertificateDraft().edit(EntryField.NAME, "自行填写")
            .edit(EntryField.ISSUER, "").edit(EntryField.DATE, "2025-10-20").suggest(read)
        assertEquals("自行填写", draft[EntryField.NAME])
        assertEquals("2025-10-20", draft[EntryField.DATE])
        assertEquals("", draft[EntryField.ISSUER])
        assertEquals("个人项目", draft[EntryField.ROLE])
        assertEquals(4, draft.suggestions.size)
    }

    @Test fun undoKeepsCorrectionsAndRestoresDefaultDateFallback() {
        val draft = CertificateDraft().suggest(read)
        assertEquals("2025-10-18", draft[EntryField.DATE])
        val after = draft.edit(EntryField.GRADE, "二等奖").edit(EntryField.CATEGORY, "美育").undo()
        assertTrue(after.suggestions.isEmpty())
        assertEquals("二等奖", after[EntryField.GRADE])
        assertEquals("美育", after[EntryField.CATEGORY])
        assertEquals("", after[EntryField.DATE])
        assertEquals("", after[EntryField.NAME])
    }

    @Test fun changingPhotosCannotMixResults() {
        val draft = CertificateDraft().suggest(read).edit(EntryField.GRADE, "")
            .suggest(CertificateFields(awardName = "新比赛", grade = "第二名"))
        assertEquals("", draft[EntryField.DATE])
        assertEquals("", draft[EntryField.GRADE])
        assertEquals(mapOf(EntryField.NAME to "新比赛"), draft.suggestions)
    }

    @Test fun savedRecordIsProtectedIncludingItsActualDate() {
        val original = AwardRecord(wuyu = "体育", awardName = "原名称", awardDate = "2024-09-01")
        val draft = CertificateDraft.from(original).suggest(read)
        assertEquals("体育", draft[EntryField.CATEGORY])
        assertEquals("原名称", draft[EntryField.NAME])
        assertEquals("2024-09-01", draft.undo()[EntryField.DATE])
        assertEquals("校级", draft[EntryField.LEVEL])
    }

    @Test fun savedStateRoundTripPreservesOwnership() {
        val draft = CertificateDraft().suggest(read).edit(EntryField.GRADE, "")
        val data = ByteArrayOutputStream()
        ObjectOutputStream(data).use { it.writeObject(draft) }
        val restored = ObjectInputStream(ByteArrayInputStream(data.toByteArray())).use {
            it.readObject() as CertificateDraft
        }
        assertEquals(draft, restored)
        assertEquals("", restored.undo().suggest(read)[EntryField.GRADE])
    }
}
