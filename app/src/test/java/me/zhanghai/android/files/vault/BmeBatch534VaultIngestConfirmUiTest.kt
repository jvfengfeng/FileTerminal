package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第534批：保险箱导入登记（确认弹窗预检与策略）UI 复查纯逻辑（手工核算）。
// 1) checkedRowContentDescription534：读屏回完整原名与完整编号名，视觉406截断不变。
// 2) strategyStateDescription534：策略钮读屏回标签加已选/未选状态词，视觉勾选前缀不变。
// 既有口径回归：444顶部去重/确认门/lineOf截断、506进度百分比与失败名、75基本判定。
class BmeBatch534VaultIngestConfirmUiTest {

    @Test fun checkedRowFullName() {
        // 短名：与 lineOf 逐字同（无截断时读屏与视觉一致）
        val shortC = VaultImportCheck.Checked(VaultImportCheck.Entry("c.txt", 7L), VaultImportCheck.Issue.OK, "c.txt", true)
        assertEquals("c.txt · 7 字节 · 正常 · 将导入", VaultImportCheck.checkedRowContentDescription534(shortC))
        assertEquals(VaultImportCheck.lineOf(shortC), VaultImportCheck.checkedRowContentDescription534(shortC))
        // 长名：视觉截断28字（444），读屏回完整原名（手工核算：40个a加后缀）
        val longName = "a".repeat(40) + ".txt"
        val longC = VaultImportCheck.Checked(VaultImportCheck.Entry(longName, 123L), VaultImportCheck.Issue.OK, longName, true)
        assertEquals(28, VaultImportCheck.lineOf(longC).substringBefore(" ·").length)
        assertEquals(longName + " · 123 字节 · 正常 · 将导入", VaultImportCheck.checkedRowContentDescription534(longC))
        // 自动编号：读屏完整编号名（不过406截断），问题与动作词同 lineOf
        val orig = "b".repeat(40) + ".log"
        val numbered = "b".repeat(40) + " (1).log"
        val autoC = VaultImportCheck.Checked(VaultImportCheck.Entry(orig, 5L), VaultImportCheck.Issue.SAME_NAME, numbered, true)
        assertEquals(orig + " · 5 字节 · 同名冲突 · 编号为 " + numbered, VaultImportCheck.checkedRowContentDescription534(autoC))
        // 跳过条：问题与跳过词同 lineOf，文件夹大小段为文件夹
        val skipC = VaultImportCheck.Checked(VaultImportCheck.Entry("dir", 0L, isDirectory = true), VaultImportCheck.Issue.UNSUPPORTED, "dir", false)
        assertEquals("dir · 文件夹 · 不支持 · 将跳过（不支持）", VaultImportCheck.checkedRowContentDescription534(skipC))
    }

    @Test fun strategyState() {
        // 手工核算：标签加状态词，选中与否互斥
        assertEquals("自动编号，已选", VaultImportCheck.strategyStateDescription534(VaultImportCheck.Strategy.AUTO_RENAME, VaultImportCheck.Strategy.AUTO_RENAME))
        assertEquals("自动编号，未选", VaultImportCheck.strategyStateDescription534(VaultImportCheck.Strategy.AUTO_RENAME, VaultImportCheck.Strategy.SKIP_SAME))
        assertEquals("跳过同名，已选", VaultImportCheck.strategyStateDescription534(VaultImportCheck.Strategy.SKIP_SAME, VaultImportCheck.Strategy.SKIP_SAME))
        assertEquals("跳过同名，未选", VaultImportCheck.strategyStateDescription534(VaultImportCheck.Strategy.SKIP_SAME, VaultImportCheck.Strategy.AUTO_RENAME))
    }

    @Test fun regression444_506() {
        // 444：顶部恒空去重与确认门逐值不变
        assertTrue(VaultImportCheck.topNames444(listOf("a.txt")).isEmpty())
        assertFalse(VaultImportCheck.canConfirm444(emptyList()))
        val oneOk = listOf(VaultImportCheck.Checked(VaultImportCheck.Entry("ok.txt", 5L), VaultImportCheck.Issue.OK, "ok.txt", true))
        assertTrue(VaultImportCheck.canConfirm444(oneOk))
        // 506：进度百分比与当前名截断项序逐值不变
        assertEquals(33, VaultRowInfo.ingestPercent506(1L, 3L) ?: -1)
        assertEquals(100, VaultRowInfo.ingestPercent506(150L, 100L) ?: -1)
        assertEquals("a.txt（3/10）", VaultRowInfo.ingestCurrentLine333("a.txt", 2, 10))
        assertEquals("", VaultRowInfo.ingestFailedNamesText506(emptyList()))
    }
}
