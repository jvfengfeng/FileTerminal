package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch272ImportExportResultTest {

    @Test fun pendingAfterCancelAndSummaryLine() {
        assertEquals(2, VaultImportCheck.pendingAfterCancel(5, 2, 1))
        assertEquals(0, VaultImportCheck.pendingAfterCancel(3, 3, 0))
        assertEquals(0, VaultImportCheck.pendingAfterCancel(2, 3, 1))
        val checked = listOf(
            VaultImportCheck.Checked(VaultImportCheck.Entry("a.txt", 1L), VaultImportCheck.Issue.OK, "a.txt", true),
            VaultImportCheck.Checked(VaultImportCheck.Entry("b.txt", 0L), VaultImportCheck.Issue.EMPTY_FILE, "b.txt", false)
        )
        val summary = VaultImportCheck.summarize(checked, 1, 0, 2)
        assertEquals(VaultImportCheck.Summary(1, 1, 0, 2), summary)
        assertEquals("已移入 1 项；跳过 1 项；取消未处理 2 项", summary.line())
    }

    @Test fun gateAndFailureDetails() {
        assertEquals("保险箱已上锁", VaultImportCheck.gateFailureLabel(true))
        assertEquals("已有导入进行中", VaultImportCheck.gateFailureLabel(false))
        assertEquals("未知原因", VaultExportCheck.sanitizeFailureDetail(null))
        assertEquals("磁盘空间不足", VaultExportCheck.sanitizeFailureDetail("No space left on device"))
        assertEquals("a b", VaultExportCheck.sanitizeFailureDetail("  a   b  "))
        assertEquals("加密失败：未知原因", VaultImportCheck.importFailureDetail(IllegalStateException()))
        assertTrue(VaultImportCheck.importFailureDetail(RuntimeException("x".repeat(50))).length <= 40 + "加密失败：".length)
    }

    @Test fun cancelledStoppedHeadline() {
        val results = listOf(
            VaultBatchOps.ItemResult("a.txt", VaultBatchOps.Outcome.SUCCESS),
            VaultBatchOps.ItemResult("b.txt", VaultBatchOps.Outcome.SKIPPED_CANCELLED, "已取消")
        )
        val summary = VaultBatchOps.summarize(results, 2, false, true)
        assertTrue(summary.cancelledStopped)
        assertEquals(1, summary.success)
        assertEquals(1, summary.skippedCount)
        assertTrue(summary.headline("导出").contains("已取消，剩余未处理"))
    }
}
