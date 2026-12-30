package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultTrashReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第282批：手工复算实际占用汇总与按实际淘汰、恢复改名标题、保险箱饱和加，与新增纯逻辑逐字对账
class BmeBatch282TrashBoundaryTest {

    private fun entry(id: String, deletedAt: Long, size: Long) =
        TrashRules.Entry(id = id, name = id + ".bin", originalPath = "/sdcard/" + id + ".bin", deletedAt = deletedAt, size = size, isDirectory = false)

    @Test fun actualTotalSizeSumsClampsOverflow() {
        // 手工核算：100 + 负值钳0 + 50 = 150
        assertEquals(150L, TrashRules.actualTotalSize(mapOf("a" to 100L, "b" to -5L, "c" to 50L)))
        assertEquals(0L, TrashRules.actualTotalSize(emptyMap()))
        // 溢出钳 Long.MAX：MAX + 1 不回绕为负
        assertEquals(Long.MAX_VALUE, TrashRules.actualTotalSize(mapOf("a" to Long.MAX_VALUE, "b" to 1L)))
    }

    @Test fun planByActualEvictsOldestKeepsNewest() {
        // 手工核算：登记大小均为 1，但实际各 100；总量实测 300，上限 250；最新 c 永不淘汰；旧到新淘汰 a 后剩 200 停，结果 [a]
        val a = entry("a", 1L, 1L); val b = entry("b", 2L, 1L); val c = entry("c", 3L, 1L)
        val actual = mapOf("a" to 100L, "b" to 100L, "c" to 100L)
        assertEquals(listOf(a), TrashRules.planCapacityEvictionByActual(listOf(c, b, a), actual, 250L))
        // 实测未超限返空：总量 200 <= 250
        assertTrue(TrashRules.planCapacityEvictionByActual(listOf(a, b), mapOf("a" to 100L, "b" to 100L), 250L).isEmpty())
        // 缺失实际按 0：仅 c 有 300 实测且为最新仍保留，返空
        assertTrue(TrashRules.planCapacityEvictionByActual(listOf(c), mapOf("c" to 300L), 250L).isEmpty())
    }

    @Test fun restoreTitleNeedsUpdateCases() {
        // 手工核算：恢复名与库标题不同且标题非空需更新；同名不更新；库无标题不更新
        assertTrue(TrashRules.restoreTitleNeedsUpdate("a (1).txt", "a.txt"))
        assertFalse(TrashRules.restoreTitleNeedsUpdate("a.txt", "a.txt"))
        assertFalse(TrashRules.restoreTitleNeedsUpdate("a (1).txt", null))
    }

    @Test fun vaultSaturatingAddAndSummarizeOverflow() {
        // 手工核算饱和加：MAX+1 钳 MAX；负值入参钳 0；正常 100+50=150
        assertEquals(Long.MAX_VALUE, VaultTrashReminder.saturatingAdd(Long.MAX_VALUE, 1L))
        assertEquals(7L, VaultTrashReminder.saturatingAdd(-3L, 7L))
        assertEquals(150L, VaultTrashReminder.saturatingAdd(100L, 50L))
        // summarize 溢出：两文件各 Long.MAX 与 1，占用钳 MAX 不为负
        val now = 1000000000000L
        val entries = listOf(
            VaultTrashReminder.Entry("a", Long.MAX_VALUE, false, now),
            VaultTrashReminder.Entry("b", 1L, false, now)
        )
        val reminder = VaultTrashReminder.summarize(entries, now)
        assertEquals(Long.MAX_VALUE, reminder.bytes)
        assertEquals(2, reminder.fileCount)
    }
}
