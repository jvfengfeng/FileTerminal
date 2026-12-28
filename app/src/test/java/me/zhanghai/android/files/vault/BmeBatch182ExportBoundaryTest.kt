package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第182批：打印与导出边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch182ExportBoundaryTest {

    @Test fun sanitizeExportNameRules() {
        // 合法名原样；斜杠与反斜杠与控制字符替换为下划线；空与点与双点回退默认名；首尾空白裁剪
        assertEquals("photo.jpg", VaultBatchOps.sanitizeExportName("photo.jpg"))
        assertEquals("a_b_c.txt", VaultBatchOps.sanitizeExportName("a/b\\c.txt"))
        assertEquals("a_b.txt", VaultBatchOps.sanitizeExportName("a\u0001b.txt"))
        assertEquals("exported", VaultBatchOps.sanitizeExportName(""))
        assertEquals("exported", VaultBatchOps.sanitizeExportName("   "))
        assertEquals("exported", VaultBatchOps.sanitizeExportName("."))
        assertEquals("exported", VaultBatchOps.sanitizeExportName(".."))
        assertEquals("name.txt", VaultBatchOps.sanitizeExportName("  name.txt  "))
    }

    @Test fun cancelledOutcomeCountsAsSkipped() {
        // 1 成功 + 1 失败 + 1 已取消 + 1 不存在：跳过计取消与不存在共 2
        val results = listOf(
            VaultBatchOps.ItemResult("a.txt", VaultBatchOps.Outcome.SUCCESS),
            VaultBatchOps.ItemResult("b.txt", VaultBatchOps.Outcome.FAILED, "导出失败"),
            VaultBatchOps.ItemResult("c.txt", VaultBatchOps.Outcome.SKIPPED_CANCELLED, "已取消"),
            VaultBatchOps.ItemResult("d.txt", VaultBatchOps.Outcome.SKIPPED_NOT_FOUND, "节点已不存在")
        )
        val summary = VaultBatchOps.summarize(results, 4, false)
        assertEquals(1, summary.success)
        assertEquals(1, summary.failedCount)
        assertEquals(2, summary.skippedCount)
        assertTrue(summary.detailLines().any { it.contains("已取消") })
        assertFalse(VaultBatchOps.isCancelledRequested(false))
        assertTrue(VaultBatchOps.isCancelledRequested(true))
    }
}
