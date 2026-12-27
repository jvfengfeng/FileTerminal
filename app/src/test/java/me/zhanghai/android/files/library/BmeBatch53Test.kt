package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.SleepTimer
import me.zhanghai.android.files.ui.reader.TtsSleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class BmeBatch53Test {

    private fun e(key: String, title: String, scope: String = "local", type: String = "novel", progress: Boolean = false, fav: Boolean = false, rating: Int = 0, tags: Int = 0, opened: Long = 0L) =
        DuplicateDetection.EntryView(key, title, scope, type, progress, fav, rating, tags, opened)

    @Test fun normalizeRules() {
        assertEquals("story", DuplicateDetection.normalizeTitle("Story.txt"))
        assertEquals("story", DuplicateDetection.normalizeTitle("Story\uFF0Etxt"))
        assertEquals("a b c", DuplicateDetection.normalizeTitle("  A\u3000 B\tC  "))
        assertEquals("a b", DuplicateDetection.normalizeTitle("a   b"))
        assertEquals("(x)", DuplicateDetection.normalizeTitle("\uFF08X\uFF09"))
        assertEquals("(x)", DuplicateDetection.normalizeTitle("(x)"))
        assertEquals("abc 123! ?", DuplicateDetection.normalizeTitle("\uFF21\uFF22\uFF23 \uFF11\uFF12\uFF13\uFF01 \uFF1F"))
        assertEquals(".hidden", DuplicateDetection.normalizeTitle(".hidden"))
        assertEquals("", DuplicateDetection.normalizeTitle("   "))
    }

    @Test fun groupingAndKeepPriority() {
        val groups = DuplicateDetection.findDuplicates(listOf(
            e("f:/a/Story.txt", "Story.txt"),
            e("f:/b/story .txt", "story .txt"),
            e("f:/c/STORY", "STORY", progress = true),
            e("f:/d/Other.txt", "Other.txt"),
            e("v:1", "Story.txt", scope = "vault"),
            e("v:2", "Story2.txt", scope = "vault")
        ))
        assertEquals(1, groups.size)
        assertEquals("story", groups[0].normalizedTitle)
        assertEquals("local", groups[0].scope)
        assertEquals("novel", groups[0].type)
        assertEquals(3, groups[0].entries.size)
        assertEquals("f:/c/STORY", groups[0].suggestedKeepKey)
        assertEquals("f:/c/STORY", groups[0].entries.first().key)
    }

    @Test fun crossScopeAndTypeNeverMerge() {
        val groups = DuplicateDetection.findDuplicates(listOf(
            e("f:/a/Same.txt", "Same.txt", type = "novel"),
            e("v:9", "Same.txt", scope = "vault", type = "novel"),
            e("f:/b/Same.txt", "Same.txt", type = "manga"),
            e("f:/c/Same.txt", "Same.txt", type = "novel")
        ))
        assertEquals(1, groups.size)
        assertEquals("novel", groups[0].type)
        assertEquals(2, groups[0].entries.size)
    }

    @Test fun keepPriorityChain() {
        val groups = DuplicateDetection.findDuplicates(listOf(
            e("k1", "T.txt", fav = true, rating = 5, tags = 8, opened = 999L),
            e("k2", "t.TXT", progress = true),
            e("k3", "t.epub", fav = true, rating = 2, tags = 1, opened = 500L),
            e("k4", "T .txt", fav = true, rating = 2, tags = 3, opened = 100L)
        ))
        assertEquals(1, groups.size)
        assertEquals(listOf("k2", "k1", "k4", "k3"), groups[0].entries.map { it.key })
        assertEquals("k2", groups[0].suggestedKeepKey)
    }

    @Test fun removableKeysFallback() {
        val groups = DuplicateDetection.findDuplicates(listOf(
            e("a1", "Dup.txt"), e("a2", "dup.epub", progress = true)
        ))
        assertEquals(listOf("a1"), DuplicateDetection.removableKeys(groups, emptyMap()))
        val g = groups.single()
        assertEquals(listOf("a2"), DuplicateDetection.removableKeys(groups, mapOf(g.groupId to "a1")))
        assertEquals(listOf("a1"), DuplicateDetection.removableKeys(groups, mapOf(g.groupId to "nope")))
    }

    @Test fun duplicateTexts() {
        assertEquals("将移除 2 条重复的媒体库记录（分组引用、进度、收藏、评分、标签等关联数据一并清除）。不会删除任何实际文件或保险箱内容，源文件仍在原位置。此操作仅影响媒体库记录，确定吗？", DuplicateDetection.confirmText(2))
        assertEquals("没有发现重复条目", DuplicateDetection.emptyText())
    }

    @Test fun sleepTimerRules() {
        assertEquals(listOf(0, 15, 30, 60, -1), SleepTimer.OPTIONS)
        assertEquals(0, SleepTimer.restoreIndex(99))
        assertEquals(4, SleepTimer.restoreIndex(-1))
        assertEquals(0, SleepTimer.valueOf(99))
        assertEquals(0, SleepTimer.nextIndex(4))
        assertEquals("定时关", SleepTimer.label(0))
        assertEquals("定时15分钟", SleepTimer.label(15))
        assertEquals("播完本集", SleepTimer.label(-1))
        assertEquals("定时关", SleepTimer.label(777))
        assertEquals(900000L, SleepTimer.durationMs(15))
        assertEquals(0L, SleepTimer.durationMs(-1))
        assertEquals(-1L, SleepTimer.remainingMs(0L, 100L))
        assertEquals(500L, SleepTimer.remainingMs(1500L, 1000L))
        assertEquals(0L, SleepTimer.remainingMs(1000L, 1500L))
        assertTrue(SleepTimer.isExpired(1000L, 1000L))
        assertFalse(SleepTimer.isExpired(1000L, 999L))
        assertFalse(SleepTimer.isExpired(0L, 999999L))
        assertTrue(SleepTimer.shouldStopAtEpisodeEnd(-1, true))
        assertFalse(SleepTimer.shouldStopAtEpisodeEnd(-1, false))
        assertFalse(SleepTimer.shouldStopAtEpisodeEnd(15, true))
        assertEquals("定时", SleepTimer.buttonText(0, -1L))
        assertEquals("播完本集", SleepTimer.buttonText(-1, -1L))
        assertEquals("定时15分钟", SleepTimer.buttonText(15, -1L))
        assertEquals("定时15分钟", SleepTimer.buttonText(15, 900000L))
        assertEquals("定时14分钟", SleepTimer.buttonText(15, 840000L))
    }

    @Test fun ttsSleepTimerRules() {
        assertEquals(listOf(0, 15, 30, 60), TtsSleepTimer.OPTIONS)
        assertEquals("tts_sleep_timer", TtsSleepTimer.PREF_KEY)
        assertEquals(0, TtsSleepTimer.restoreIndex(45))
        assertEquals("朗读定时关", TtsSleepTimer.label(0))
        assertEquals("朗读30分钟", TtsSleepTimer.label(30))
        assertEquals("朗读定时关", TtsSleepTimer.label(12345))
        assertTrue(TtsSleepTimer.isEnabled(60))
        assertFalse(TtsSleepTimer.isEnabled(0))
        assertEquals(1800000L, TtsSleepTimer.durationMs(30))
        assertEquals(-1L, TtsSleepTimer.remainingMs(0L, 5L))
        assertTrue(TtsSleepTimer.isExpired(2000L, 2000L))
        assertFalse(TtsSleepTimer.isExpired(0L, 2000L))
    }
}
