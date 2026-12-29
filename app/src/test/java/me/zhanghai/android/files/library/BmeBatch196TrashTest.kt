package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第196批：回收站容量淘汰、清空汇总与半成品丢弃纯逻辑（TrashRules），与存储与接线同源。 */
class BmeBatch196TrashTest {

    private fun entry(id: String, deletedAt: Long, size: Long) =
        TrashRules.Entry(id = id, name = id + ".bin", originalPath = "/sdcard/" + id + ".bin", deletedAt = deletedAt, size = size, isDirectory = false)

    @Test fun capacityLimitValue() {
        // 手工核算：512MiB = 512 * 1024 * 1024 = 536870912。
        assertEquals(536870912L, TrashRules.MAX_TRASH_BYTES)
    }

    @Test fun totalSizeSumsAndClampsNegative() {
        // 手工核算：100 + 0(负值钳0) + 50 = 150。
        assertEquals(150L, TrashRules.totalSize(listOf(entry("a", 1L, 100L), entry("b", 2L, -5L), entry("c", 3L, 50L))))
        assertEquals(0L, TrashRules.totalSize(emptyList()))
    }

    @Test fun evictionWhenOverCapOldestFirstKeepsNewest() {
        // 手工核算：总量 300，上限 250。最新 c(3,100) 永不淘汰；按旧到新淘汰 a(1,100) 后剩 200 <=250 停。结果 [a]。
        val a = entry("a", 1L, 100L); val b = entry("b", 2L, 100L); val c = entry("c", 3L, 100L)
        val plan = TrashRules.planCapacityEviction(listOf(c, b, a), 250L)
        assertEquals(listOf(a), plan)
    }

    @Test fun evictionUnderCapEmpty() {
        // 手工核算：总量 200 <= 250，未超限返空。
        val plan = TrashRules.planCapacityEviction(listOf(entry("a", 1L, 100L), entry("b", 2L, 100L)), 250L)
        assertTrue(plan.isEmpty())
    }

    @Test fun evictionSingleHugeNewestKept() {
        // 手工核算：仅一条 1000 > 上限 250，但它是最新一条，永不淘汰，返空（不误删当前刚删除的唯一大文件）。
        val plan = TrashRules.planCapacityEviction(listOf(entry("only", 1L, 1000L)), 250L)
        assertTrue(plan.isEmpty())
    }

    @Test fun evictionTieBreakNewestById() {
        // 手工核算：总量 300 上限 250；删除时间并列 5 时 id 较大 b 为最新保留，淘汰 a 后剩 200 停。结果 [a]。
        val a = entry("a", 5L, 100L); val b = entry("b", 5L, 100L); val old = entry("z", 1L, 100L)
        val plan = TrashRules.planCapacityEviction(listOf(a, b, old), 250L)
        assertEquals(listOf(old), plan)
    }

    @Test fun clearSummaryWording() {
        // 手工核算：3总3清为全清句；3总1清为部分失败句含失败数 2；0总0清为已清空 0 项。
        assertEquals("已清空 3 项", TrashRules.clearSummary(3, 3))
        assertEquals("已清空 1 项，2 项删除失败仍在回收站", TrashRules.clearSummary(3, 1))
        assertEquals("已清空 0 项", TrashRules.clearSummary(0, 0))
    }

    @Test fun discardPartialCopyPolicy() {
        // 手工核算四组合：中断且未完成丢弃；完成不丢弃(含中断发生在收尾后)；未中断不丢弃；未中断已完成不丢弃。
        assertTrue(TrashRules.shouldDiscardPartialCopy(interrupted = true, completed = false))
        assertFalse(TrashRules.shouldDiscardPartialCopy(interrupted = true, completed = true))
        assertFalse(TrashRules.shouldDiscardPartialCopy(interrupted = false, completed = false))
        assertFalse(TrashRules.shouldDiscardPartialCopy(interrupted = false, completed = true))
    }
}
