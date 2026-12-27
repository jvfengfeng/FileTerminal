package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.IntroSkip
import me.zhanghai.android.files.ui.reader.ChapterToast
import me.zhanghai.android.files.ui.reader.MangaSpreadGap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch32Test {

    // ---- 任务 1 视频片头跳过（档位/判定/跳点钳制） ----
    @Test fun introSkipRules() {
        assertEquals("__intro_skip_index__", IntroSkip.PREF_KEY)
        assertEquals(listOf(0, 30, 60, 90, 120), IntroSkip.VALUES_SEC)
        assertEquals(0, IntroSkip.DEFAULT_INDEX)
        assertEquals(0, IntroSkip.secondsOf(0))
        assertEquals(30, IntroSkip.secondsOf(1))
        assertEquals(120, IntroSkip.secondsOf(4))
        // 非法档位回退默认 0；step 钳制不回绕
        assertEquals(0, IntroSkip.restoreIndex(99))
        assertEquals(0, IntroSkip.restoreIndex(-1))
        assertEquals(0, IntroSkip.step(0, -1))
        assertEquals(4, IntroSkip.step(4, 1))
        assertEquals(2, IntroSkip.step(1, 1))
        assertEquals("跳片头 0秒", IntroSkip.label(0))
        assertEquals("跳片头 30秒", IntroSkip.label(1))
        assertEquals("跳片头 120秒", IntroSkip.label(4))
        // shouldSkip：档位>0 且 saved<=1000（MIN_RESUME_MS 从头口径）才跳；有续播进度恒不跳；档位 0 恒不跳
        assertEquals(false, IntroSkip.shouldSkip(0, 0L))
        assertEquals(false, IntroSkip.shouldSkip(0, 5000L))
        assertEquals(true, IntroSkip.shouldSkip(1, 0L))
        assertEquals(true, IntroSkip.shouldSkip(1, 1000L))
        assertEquals(false, IntroSkip.shouldSkip(1, 1001L))
        assertEquals(false, IntroSkip.shouldSkip(4, 60_000L))
        // 跳点：秒数×1000；总长未知/档位 0 不跳；不超过总时长-5 秒
        assertEquals(0L, IntroSkip.skipPositionMs(0, 600_000L))
        assertEquals(0L, IntroSkip.skipPositionMs(1, 0L))
        assertEquals(0L, IntroSkip.skipPositionMs(1, -1L))
        assertEquals(30_000L, IntroSkip.skipPositionMs(1, 600_000L))
        assertEquals(120_000L, IntroSkip.skipPositionMs(4, 600_000L))
        // 短视频：总长 40 秒、档位 120 秒 -> 钳到 40000-5000=35000
        assertEquals(35_000L, IntroSkip.skipPositionMs(4, 40_000L))
        // 总长恰 5 秒（maxPos=0）不跳；总长 6 秒、档位 30 秒 -> 钳到 6000-5000=1000
        assertEquals(0L, IntroSkip.skipPositionMs(1, 5_000L))
        assertEquals(1_000L, IntroSkip.skipPositionMs(1, 6_000L))
        // 非法档位回退 0 秒不跳
        assertEquals(0L, IntroSkip.skipPositionMs(99, 600_000L))
    }

    // ---- 任务 2 漫画双页中缝（档位/就近/仅双页生效） ----
    @Test fun mangaSpreadGapRules() {
        assertEquals("spread_gap", MangaSpreadGap.PREF_KEY)
        assertEquals(listOf(0, 4, 8, 16), MangaSpreadGap.LEVELS_DP)
        assertEquals(0, MangaSpreadGap.DEFAULT_INDEX)
        assertEquals(0, MangaSpreadGap.dpOf(0))
        assertEquals(4, MangaSpreadGap.dpOf(1))
        assertEquals(8, MangaSpreadGap.dpOf(2))
        assertEquals(16, MangaSpreadGap.dpOf(3))
        assertEquals(0, MangaSpreadGap.dpOf(99))
        assertEquals(0, MangaSpreadGap.dpOf(-1))
        assertEquals(0, MangaSpreadGap.restoreIndex(99))
        assertEquals(0, MangaSpreadGap.step(0, -1))
        assertEquals(3, MangaSpreadGap.step(3, 1))
        assertEquals(1, MangaSpreadGap.step(0, 1))
        assertEquals("0dp", MangaSpreadGap.label(0))
        assertEquals("16dp", MangaSpreadGap.label(3))
        // 最近档（严格 < 更新，等距取较低档）：2 在 0/4 等距 -> 0；6 在 4/8 等距 -> 1(4dp)；12 在 8/16 等距 -> 2(8dp)
        assertEquals(0, MangaSpreadGap.nearestIndex(2))
        assertEquals(1, MangaSpreadGap.nearestIndex(3))
        assertEquals(1, MangaSpreadGap.nearestIndex(6))
        assertEquals(2, MangaSpreadGap.nearestIndex(7))
        assertEquals(2, MangaSpreadGap.nearestIndex(12))
        assertEquals(3, MangaSpreadGap.nearestIndex(13))
        assertEquals(3, MangaSpreadGap.nearestIndex(100))
        assertEquals(0, MangaSpreadGap.nearestIndex(-5))
        assertEquals(16, MangaSpreadGap.clampDp(100))
        // 仅双页（mode=1）生效
        assertEquals(8, MangaSpreadGap.effectiveDp(2, 1))
        assertEquals(0, MangaSpreadGap.effectiveDp(2, 0))
        assertEquals(0, MangaSpreadGap.effectiveDp(2, 2))
        assertEquals(0, MangaSpreadGap.effectiveDp(0, 1))
    }

    // ---- 任务 3 小说翻章提示（缺键默认开/取反/文案与保险箱脱敏） ----
    @Test fun chapterToastRules() {
        assertEquals("chapter_toast", ChapterToast.PREF_KEY)
        assertEquals(true, ChapterToast.DEFAULT_ENABLED)
        assertEquals(true, ChapterToast.restore(false, false))
        assertEquals(true, ChapterToast.restore(false, true))
        assertEquals(false, ChapterToast.restore(true, false))
        assertEquals(true, ChapterToast.restore(true, true))
        assertEquals(false, ChapterToast.next(true))
        assertEquals(true, ChapterToast.next(false))
        assertEquals("翻章提示开", ChapterToast.label(true))
        assertEquals("翻章提示关", ChapterToast.label(false))
        assertEquals(true, ChapterToast.shouldShow(true))
        assertEquals(false, ChapterToast.shouldShow(false))
        // 本地：章号+章名；保险箱只章号不拼章名；空章名只章号；负索引钳 0
        assertEquals("第 1 章 开篇", ChapterToast.messageOf(0, "开篇", false))
        assertEquals("第 5 章 终局", ChapterToast.messageOf(4, "终局", false))
        assertEquals("第 5 章", ChapterToast.messageOf(4, "终局", true))
        assertFalse(ChapterToast.messageOf(4, "终局", true).contains("终局"))
        assertEquals("第 5 章", ChapterToast.messageOf(4, "", false))
        assertEquals("第 5 章", ChapterToast.messageOf(4, "  ", false))
        assertEquals("第 1 章 x", ChapterToast.messageOf(-1, "x", false))
    }
}
