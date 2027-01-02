package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第444批 保险箱导入文件选择与冲突提示界面 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch444ImportConfirmUiTest {

    @Test fun topNamesDedup444() {
        // 第444批：顶部复述前6项已删，恒空（下方预检全量列表为唯一准绳）
        assertTrue(VaultImportCheck.topNames444(listOf("a.txt", "b.txt")).isEmpty())
        assertTrue(VaultImportCheck.topNames444(emptyList()).isEmpty())
        assertEquals(0, VaultImportCheck.topNames444((1..9).map { "n" + it + ".txt" }).size)
    }

    @Test fun canConfirm444Gates() {
        // 空预检与全跳过不可点；任一应导入可点
        assertFalse(VaultImportCheck.canConfirm444(emptyList()))
        val allSkip = listOf(
            VaultImportCheck.Checked(VaultImportCheck.Entry("e.txt", 0L), VaultImportCheck.Issue.EMPTY_FILE, "e.txt", false),
            VaultImportCheck.Checked(VaultImportCheck.Entry("dup.txt", 3L), VaultImportCheck.Issue.SAME_NAME, null, false)
        )
        assertFalse(VaultImportCheck.canConfirm444(allSkip))
        val oneOk = allSkip + VaultImportCheck.Checked(VaultImportCheck.Entry("ok.txt", 5L), VaultImportCheck.Issue.OK, "ok.txt", true)
        assertTrue(VaultImportCheck.canConfirm444(oneOk))
    }

    @Test fun lineOfLongNameTruncatesWithExtension() {
        // 长名截断28字同第406批口径：首字省略号加尾段保短扩展名（.txt 4字含点，头取23字，共28字）
        val longName = "a".repeat(40) + ".txt"
        val c = VaultImportCheck.Checked(VaultImportCheck.Entry(longName, 123L), VaultImportCheck.Issue.OK, longName, true)
        val line = VaultImportCheck.lineOf(c)
        val expectedShown = "\u2026" + "a".repeat(23) + ".txt"
        assertEquals(28, expectedShown.length)
        assertEquals(expectedShown + " \u00b7 123 \u5b57\u8282 \u00b7 \u6b63\u5e38 \u00b7 \u5c06\u5bfc\u5165", line)
    }

    @Test fun lineOfAutoRenameTruncatesBothNames() {
        // 第563批变更：行首回原始文件名（原名同样经406截断为28字），编号名只在后段"编号为"出现一次（原名与编号后名各自406截断）
        val raw = "b".repeat(40) + " (1).log"
        val orig = "b".repeat(40) + ".log"
        val c = VaultImportCheck.Checked(VaultImportCheck.Entry(orig, 5L), VaultImportCheck.Issue.SAME_NAME, raw, true)
        val line = VaultImportCheck.lineOf(c)
        val shownNum = VaultBatchRename.truncatePreviewName406(raw)
        val shownOrig = VaultBatchRename.truncatePreviewName406(orig)
        assertEquals(28, shownNum.length)
        assertEquals(shownOrig + " \u00b7 5 \u5b57\u8282 \u00b7 \u540c\u540d\u51b2\u7a81 \u00b7 " + "\u7f16\u53f7\u4e3a " + shownNum, line)
    }

    @Test fun lineOfShortNameRegression() {
        // 短名逐字不变（第75/272批回归）：文件名加大小加正常加将导入
        val c = VaultImportCheck.Checked(VaultImportCheck.Entry("c.txt", 7L), VaultImportCheck.Issue.OK, "c.txt", true)
        assertEquals("c.txt \u00b7 7 \u5b57\u8282 \u00b7 \u6b63\u5e38 \u00b7 \u5c06\u5bfc\u5165", VaultImportCheck.lineOf(c))
    }
}