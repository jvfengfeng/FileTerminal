package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch168GhostCleanupTest {

    @Test fun entryRemovalClearsDailySpent() {
        val source = LinkedHashMap<String, Map<String, Long>>()
        source["f:/a.txt"] = linkedMapOf("2026-12-01" to 10_000L)
        source["v:node-1"] = linkedMapOf("2026-12-02" to 20_000L, "2026-12-03" to 5_000L)
        source["f:/keep.txt"] = linkedMapOf("2026-12-04" to 7_000L)
        val next = EntryRemovalCleanup.withoutDailySpent(source, listOf("f:/a.txt", "v:node-1"))
        assertEquals(1, next.size)
        assertEquals(setOf("f:/keep.txt"), next.keys)
        assertEquals(7_000L, next["f:/keep.txt"]?.get("2026-12-04"))
        assertEquals(3, source.size) // 原表不被修改
    }

    @Test fun entryRemovalEmptyKeysUnchanged() {
        val source = linkedMapOf("f:/a.txt" to linkedMapOf("2026-12-01" to 1L))
        val next = EntryRemovalCleanup.withoutDailySpent(source, emptyList())
        assertEquals(1, next.size)
        assertEquals(1L, next["f:/a.txt"]?.get("2026-12-01"))
    }

    @Test fun dailySpentHitCountManual() {
        val tableKeys = listOf("f:/a.txt", "v:node-1", "f:/keep.txt")
        // 复算（按 key 计、跨天多日计数归同一 key 只计 1）：f:/a.txt 在表内命中 1，未命中的 v:missing 计 0，合计 1（旧期望 2 把缺失 key 误计为命中）
        assertEquals(1, EntryRemovalCleanup.dailySpentHitCount(tableKeys, listOf("f:/a.txt", "v:missing")))
        assertEquals(0, EntryRemovalCleanup.dailySpentHitCount(tableKeys, emptyList()))
        assertEquals(3, EntryRemovalCleanup.dailySpentHitCount(tableKeys, tableKeys))
    }

    @Test fun playlistFilterManual() {
        val existing = setOf("f:/x.mp4", "f:/z.mp4")
        val keys = listOf("f:/x.mp4", "f:/y.mp4", "f:/z.mp4")
        val playable = keys.filter { it in existing }
        assertEquals(listOf("f:/x.mp4", "f:/z.mp4"), playable)
        assertEquals(1, keys.size - playable.size)
        assertEquals(0, keys.filter { it in setOf("f:/nope.mp4") }.size)
    }

    @Test fun staleDetectManual() {
        val detection = StaleLibraryItems.detect(
            keys = listOf("f:/gone.txt", "f:/here.txt", "v:node-gone", "f:/gone.txt"),
            vaultUnlocked = true,
            localExists = { path -> path == "/here.txt" },
            vaultNodeExists = { nodeId -> nodeId == "node-here" }
        )
        assertEquals(2, detection.staleKeys.size) // 重复 key 只计一次：本地失效 + 保险箱失效
        assertTrue(detection.staleKeys.contains("f:/gone.txt"))
        assertTrue(detection.staleKeys.contains("v:node-gone"))
        assertEquals(2, detection.checkedLocalCount)
        assertEquals(1, detection.checkedVaultCount)
    }
}
