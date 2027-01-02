package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第506批：批量导入/导出进度与结果提示纯逻辑（手工核算）。
// 1) 导入进度百分比：Long 整除钳 0..100，总量非正回 null，处理量超总钳 100，负处理钳 0。
// 2) 完成失败名列示：只列前 3 项余项报另有 N 项，空与全空白回空串，短清单逐字不变。
// 3) 进度行当前名截断：超 28 字尾截含省略号共 28 字，短名与恰界原样，空回空串。
// 既有口径回归：333 项序拼装（截断后项序仍完整）、272 取消未处理与汇总行、
// 341/344 忙碌文案与进度比例、导出汇总计数与取消门控。
class BmeBatch506ImportProgressUiTest {

    @Test fun ingestPercent506() {
        // 手工核算：整除向下取整（1/3=33、2/3=66），恰满与超总钳 100，零处理 0
        assertEquals(0, VaultRowInfo.ingestPercent506(0L, 100L))
        assertEquals(33, VaultRowInfo.ingestPercent506(1L, 3L))
        assertEquals(66, VaultRowInfo.ingestPercent506(2L, 3L))
        assertEquals(100, VaultRowInfo.ingestPercent506(3L, 3L))
        assertEquals(100, VaultRowInfo.ingestPercent506(150L, 100L))
        assertEquals(0, VaultRowInfo.ingestPercent506(-5L, 100L))
        assertEquals(50, VaultRowInfo.ingestPercent506(50L, 100L))
        assertNull(VaultRowInfo.ingestPercent506(10L, 0L))
        assertNull(VaultRowInfo.ingestPercent506(10L, -1L))
        assertNull(VaultRowInfo.ingestPercent506(0L, 0L))
    }

    @Test fun ingestFailedNamesText506() {
        assertEquals("", VaultRowInfo.ingestFailedNamesText506(emptyList()))
        assertEquals("", VaultRowInfo.ingestFailedNamesText506(listOf("  ", "")))
        assertEquals("a.txt（加密失败）", VaultRowInfo.ingestFailedNamesText506(listOf("a.txt（加密失败）")))
        assertEquals("a、b、c", VaultRowInfo.ingestFailedNamesText506(listOf("a", "b", "c")))
        assertEquals("a、b、c…另有 2 项未列出", VaultRowInfo.ingestFailedNamesText506(listOf("a", "b", "c", "d", "e")))
        assertEquals("a、b、c…另有 1 项未列出", VaultRowInfo.ingestFailedNamesText506(listOf("a", "b", "c", "d")))
    }

    @Test fun ingestCurrentName506() {
        assertEquals("", VaultRowInfo.ingestCurrentName506(""))
        assertEquals("", VaultRowInfo.ingestCurrentName506(null))
        assertEquals("短名.txt", VaultRowInfo.ingestCurrentName506("  短名.txt  "))
        val longName506 = "a".repeat(35)
        val clipped506 = VaultRowInfo.ingestCurrentName506(longName506)
        assertEquals(28, clipped506.length)
        assertTrue(clipped506.endsWith("…"))
        // 截断后与项序拼装：项序后缀完整（333 既有口径回归）
        val line506 = VaultRowInfo.ingestCurrentLine333(clipped506, 2, 10)
        assertEquals(clipped506 + "（3/10）", line506)
        assertEquals("a.txt（3/10）", VaultRowInfo.ingestCurrentLine333("a.txt", 2, 10))
        assertEquals("1/10", VaultRowInfo.ingestCurrentLine333("", 0, 10))
    }

    @Test fun importSummaryRegression272() {
        assertEquals(2, VaultImportCheck.pendingAfterCancel(5, 2, 1))
        assertEquals(0, VaultImportCheck.pendingAfterCancel(3, 3, 0))
        val checked506 = listOf(
            VaultImportCheck.Checked(VaultImportCheck.Entry("a.txt", 1L), VaultImportCheck.Issue.OK, "a.txt", true),
            VaultImportCheck.Checked(VaultImportCheck.Entry("b.txt", 0L), VaultImportCheck.Issue.EMPTY_FILE, "b.txt", false)
        )
        val summary506 = VaultImportCheck.summarize(checked506, 1, 0, 2)
        assertEquals("已移入 1 项；跳过 1 项；取消未处理 2 项", summary506.line())
        assertEquals("保险箱已上锁", VaultImportCheck.gateFailureLabel(true))
        assertTrue(VaultImportCheck.canConfirm444(checked506))
    }

    @Test fun batchProgressRegression341And344() {
        // 进度比例与忙碌文案既有口径（341 砍重复数字、344 长名截尾）
        assertNull(LoadFeedback.fraction(0L, 10L))
        assertEquals(0.5f, LoadFeedback.fraction(5L, 10L) ?: -1f)
        assertEquals("正在导出加密备份… a.txt", LoadFeedback.backupProgressText341("a.txt"))
        assertEquals("已导出 2/5 项 · b.txt", LoadFeedback.batchProgressLabel("已导出", 2, 5, "b.txt"))
        assertEquals("已导出", LoadFeedback.batchProgressLabel("已导出", 0, 0, "b.txt"))
        // 取消门控：导出可取消（忙碌时文案判导出起头由界面承载），取消中禁用、闲置不可点
        assertTrue(LoadFeedback.cancelEnabled(true, false))
        assertFalse(LoadFeedback.cancelEnabled(true, true))
        assertFalse(LoadFeedback.cancelEnabled(false, false))
        assertEquals("取消", LoadFeedback.cancelLabel(false))
        assertEquals("正在取消…", LoadFeedback.cancelLabel(true))
        // 导出汇总取消句与明细首尾省略（344）回归
        val results506 = listOf(
            VaultBatchOps.ItemResult("a.txt", VaultBatchOps.Outcome.SUCCESS),
            VaultBatchOps.ItemResult("b.txt", VaultBatchOps.Outcome.SKIPPED_CANCELLED, "已取消")
        )
        val sum506 = VaultBatchOps.summarize(results506, 2, false, true)
        assertTrue(sum506.headline("导出").contains("已取消，剩余未处理"))
        assertEquals(1, sum506.success)
        assertEquals(1, sum506.skippedCount)
    }
}