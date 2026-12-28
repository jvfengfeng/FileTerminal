package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第129批 回收站恢复与清理边界纯逻辑单测（子树占用统计 + 过期清理部分失败口径；手工复算）。 */
class BmeBatch129TrashBoundaryTest {

    private val now = 1000000000000L
    private val dayMs = 24L * 60L * 60L * 1000L

    @Test fun summarizeWithSubtreesCountsFolders() {
        // 手工复算：a 文件1000(过期31天)、b 文件2000(5天)、c 文件夹子树3文件400字节(过期40天)、d 文件500(恰30天过期)
        // files=1+1+3+1=6；bytes=1000+2000+400+500=3900；expiredCount=3；expiredBytes=1000+400+500=1900（顶层文件夹自身 5000 不计）
        val entries = listOf(
            VaultTrashReminder.Entry("a", 1000L, false, now - 31L * dayMs),
            VaultTrashReminder.Entry("b", 2000L, false, now - 5L * dayMs),
            VaultTrashReminder.Entry("c", 5000L, true, now - 40L * dayMs),
            VaultTrashReminder.Entry("d", 500L, false, now - 30L * dayMs)
        )
        val r = VaultTrashReminder.summarizeWithSubtrees(entries, mapOf("c" to (3 to 400L)), now)
        assertEquals(4, r.topCount)
        assertEquals(6, r.fileCount)
        assertEquals(3900L, r.bytes)
        assertEquals(3, r.expiredCount)
        assertEquals(1900L, r.expiredBytes)
        assertEquals(40, r.oldestDays)
        assertTrue(r.hasExpired)
        assertEquals(
            "回收站共 4 项 · 占用 3900 B · 最旧已删除 40 天 · 其中 3 项已过期（超 30 天）",
            VaultTrashReminder.reminderLine(r) { VaultTrashReminder.formatBytes(it) }
        )
        // 子树映射缺失的顶层文件夹按 0 计；负值映射钳 0；文件条目忽略映射用自身大小
        val missing = VaultTrashReminder.summarizeWithSubtrees(
            listOf(VaultTrashReminder.Entry("c", 5000L, true, now - dayMs)), emptyMap(), now
        )
        assertEquals(0, missing.fileCount)
        assertEquals(0L, missing.bytes)
        val neg = VaultTrashReminder.summarizeWithSubtrees(
            listOf(VaultTrashReminder.Entry("c", 5000L, true, now - dayMs)), mapOf("c" to (-2 to -100L)), now
        )
        assertEquals(0, neg.fileCount)
        assertEquals(0L, neg.bytes)
    }

    @Test fun purgeOutcomePartialFailure() {
        // 手工复算：total=3 成功3 -> 全清空3项；成功1 -> 部分成功1失败2；成功0 -> 失败3项；total=0 -> 无可清理；成功超界钳制
        val full = VaultTrashReminder.purgeOutcome(3, 3)
        assertEquals(3, full.succeeded); assertEquals(0, full.failed)
        assertEquals("过期条目已清空（3 项）", full.line())
        val part = VaultTrashReminder.purgeOutcome(3, 1)
        assertEquals(1, part.succeeded); assertEquals(2, part.failed)
        assertEquals("过期条目部分清空：成功 1 项，失败 2 项", part.line())
        val none = VaultTrashReminder.purgeOutcome(3, 0)
        assertEquals(0, none.succeeded); assertEquals(3, none.failed)
        assertEquals("过期条目清理失败（3 项），请检查存储空间", none.line())
        assertEquals("没有可清理的过期条目", VaultTrashReminder.purgeOutcome(0, 0).line())
        val clamp = VaultTrashReminder.purgeOutcome(2, 5)
        assertEquals(2, clamp.succeeded); assertEquals(0, clamp.failed)
        assertFalse(VaultTrashReminder.purgeOutcome(-1, -1).succeeded == 1)
    }
}
