package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import me.zhanghai.android.files.util.ShareAccessRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch344ShareExportUiTest {
    @Test fun detailDisplayShortAndEmpty() {
        val short = VaultBatchOps.summarize(listOf(
            VaultBatchOps.ItemResult("c.txt", VaultBatchOps.Outcome.FAILED, "导出失败"),
            VaultBatchOps.ItemResult("d.txt", VaultBatchOps.Outcome.SKIPPED_NOT_FOUND, "节点已不存在")
        ), total = 2)
        assertEquals("c.txt：失败，导出失败\nd.txt：跳过（已不存在），节点已不存在", short.detailDisplayText344())
        assertEquals(listOf("c.txt：失败，导出失败", "d.txt：跳过（已不存在），节点已不存在"), short.detailLines())
        val ok = VaultBatchOps.summarize(listOf(VaultBatchOps.ItemResult("x", VaultBatchOps.Outcome.SUCCESS)))
        assertEquals("", ok.detailDisplayText344())
    }
    @Test fun detailDisplayClampsAndCountsRest() {
        val longName = "long" + "a".repeat(190) + ".txt"
        val longReason = "r".repeat(50)
        val longSummary = VaultBatchOps.summarize(listOf(VaultBatchOps.ItemResult(longName, VaultBatchOps.Outcome.FAILED, longReason)), total = 1)
        val clamped = longSummary.detailDisplayText344()
        assertEquals(120, clamped.length)
        assertTrue(clamped.startsWith("long" + "a".repeat(55)))
        assertTrue(clamped.endsWith("r".repeat(50)))
        val eight = VaultBatchOps.summarize((0..7).map { VaultBatchOps.ItemResult("f" + it + ".txt", VaultBatchOps.Outcome.FAILED, "") }, total = 8)
        assertEquals("f0.txt：失败\nf1.txt：失败\nf2.txt：失败\nf3.txt：失败\nf4.txt：失败\n另有 3 项未列出", eight.detailDisplayText344())
        assertEquals(8, eight.detailLines().size)
        val five = VaultBatchOps.summarize((0..4).map { VaultBatchOps.ItemResult("f" + it + ".txt", VaultBatchOps.Outcome.FAILED, "") }, total = 5)
        assertEquals(5, five.detailDisplayText344().lines().size)
    }
    @Test fun batchProgressNameClamp344() {
        assertEquals("已删除 2/5 项 · a.txt", LoadFeedback.batchProgressLabel("已删除", 2, 5, "a.txt"))
        assertEquals("已导出 3/4 项", LoadFeedback.batchProgressLabel("已导出", 3, 4, "  "))
        assertEquals("正在删除…", LoadFeedback.batchProgressLabel("正在删除…", 0, 0, "a".repeat(40)))
        assertEquals("已导出 3/4 项 · " + "a".repeat(27) + "…", LoadFeedback.batchProgressLabel("已导出", 3, 4, "a".repeat(40)))
        assertEquals("已导出 1/1 项 · " + "b".repeat(28), LoadFeedback.batchProgressLabel("已导出", 1, 1, "b".repeat(28)))
    }
    @Test fun shareTitleKeepsShortExtension344() {
        val withExt = ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 1)
        assertEquals("x".repeat(19) + "…" + ".jpg", withExt)
        assertEquals(24, withExt.length)
        // 第443批：多文件长名改保扩展口径（整串尾截改预算截尾，单文件断言不变）
        assertEquals("x".repeat(12) + "….jpg 等3 个文件", ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 3))
        assertEquals("a".repeat(23) + "…", ShareAccessRules.shareTitle("a".repeat(40), 1))
        assertEquals("照片.jpg", ShareAccessRules.shareTitle("照片.jpg", 1))
        assertEquals("a".repeat(20) + ".lo…", ShareAccessRules.shareTitle("a".repeat(20) + ".longextension", 1))
    }
}
