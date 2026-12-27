package me.zhanghai.android.files.library

import androidx.compose.ui.text.font.FontWeight
import me.zhanghai.android.files.ui.player.OutroSkip
import me.zhanghai.android.files.ui.player.VideoPlayMode
import me.zhanghai.android.files.ui.reader.MangaStripWidth
import me.zhanghai.android.files.ui.reader.NovelFontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch33Test {

    // ---- 任务 1 视频片尾跳过（档位/触发判定/防抖口径） ----
    @Test fun outroSkipRules() {
        assertEquals("__outro_skip_index__", OutroSkip.PREF_KEY)
        assertEquals(listOf(0, 15, 30, 60, 90), OutroSkip.VALUES_SEC)
        assertEquals(0, OutroSkip.DEFAULT_INDEX)
        assertEquals(0, OutroSkip.secondsOf(0))
        assertEquals(15, OutroSkip.secondsOf(1))
        assertEquals(90, OutroSkip.secondsOf(4))
        assertEquals(0, OutroSkip.restoreIndex(99))
        assertEquals(0, OutroSkip.restoreIndex(-1))
        assertEquals(0, OutroSkip.step(0, -1))
        assertEquals(4, OutroSkip.step(4, 1))
        assertEquals(2, OutroSkip.step(1, 1))
        assertEquals("跳片尾 0秒", OutroSkip.label(0))
        assertEquals("跳片尾 30秒", OutroSkip.label(2))
        assertEquals("跳片尾 90秒", OutroSkip.label(4))
        // remainingMs：position 钳 0..duration，总长<=0 为 0
        assertEquals(10_000L, OutroSkip.remainingMs(590_000L, 600_000L))
        assertEquals(0L, OutroSkip.remainingMs(600_000L, 600_000L))
        assertEquals(600_000L, OutroSkip.remainingMs(-5L, 600_000L))
        assertEquals(0L, OutroSkip.remainingMs(700_000L, 600_000L))
        assertEquals(0L, OutroSkip.remainingMs(0L, 0L))
        assertEquals(0L, OutroSkip.remainingMs(100L, -1L))
        // shouldAdvance：档位>0、总长>0、剩余<=档位秒数、存在下一集、模式 AUTO_NEXT 五条件同真
        // 档位 30 秒（idx2）：剩余 10 秒触发；剩余 31 秒不触发
        assertEquals(true, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(true, OutroSkip.shouldAdvance(2, 570_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(false, OutroSkip.shouldAdvance(2, 569_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        // 档位 0 不跳；总长未知不跳
        assertEquals(false, OutroSkip.shouldAdvance(0, 590_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 0L, 0, 3, VideoPlayMode.AUTO_NEXT))
        // 单集（无下一集）/末集不触发；越界索引不触发
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 1, VideoPlayMode.AUTO_NEXT))
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 2, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, -1, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 0, VideoPlayMode.AUTO_NEXT))
        // 循环模式/关模式不触发
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 3, VideoPlayMode.LOOP_ONE))
        assertEquals(false, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 3, VideoPlayMode.OFF))
        // 非法档位回退 0 秒不跳；已播完（剩余 0）且档位>0/模式对/有下一集仍触发（与「剩余<=档位」口径一致）
        assertEquals(false, OutroSkip.shouldAdvance(99, 590_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(true, OutroSkip.shouldAdvance(1, 600_000L, 600_000L, 1, 3, VideoPlayMode.AUTO_NEXT))
    }

    // ---- 任务 2 漫画条漫宽度（档位/比例/最近档/仅条漫生效） ----
    @Test fun mangaStripWidthRules() {
        assertEquals("strip_width", MangaStripWidth.PREF_KEY)
        assertEquals(listOf(100, 90, 80, 70), MangaStripWidth.PERCENTS)
        assertEquals(0, MangaStripWidth.DEFAULT_INDEX)
        assertEquals(100, MangaStripWidth.percentOf(0))
        assertEquals(90, MangaStripWidth.percentOf(1))
        assertEquals(80, MangaStripWidth.percentOf(2))
        assertEquals(70, MangaStripWidth.percentOf(3))
        assertEquals(100, MangaStripWidth.percentOf(99))
        assertEquals(1.0f, MangaStripWidth.fractionOf(0), 0.0001f)
        assertEquals(0.9f, MangaStripWidth.fractionOf(1), 0.0001f)
        assertEquals(0.7f, MangaStripWidth.fractionOf(3), 0.0001f)
        assertEquals(0, MangaStripWidth.restoreIndex(99))
        assertEquals(0, MangaStripWidth.restoreIndex(-1))
        assertEquals(0, MangaStripWidth.step(0, -1))
        assertEquals(3, MangaStripWidth.step(3, 1))
        assertEquals(1, MangaStripWidth.step(0, 1))
        assertEquals(2, MangaStripWidth.step(3, -1))
        assertEquals("全宽", MangaStripWidth.label(0))
        assertEquals("90%", MangaStripWidth.label(1))
        assertEquals("70%", MangaStripWidth.label(3))
        // 最近档（严格 < 更新，等距取先出现即更宽档）：95 在 100/90 等距 -> 0(100)；85 等距 -> 1(90)；75 等距 -> 2(80)
        assertEquals(0, MangaStripWidth.nearestIndex(95))
        assertEquals(1, MangaStripWidth.nearestIndex(94))
        assertEquals(1, MangaStripWidth.nearestIndex(85))
        assertEquals(2, MangaStripWidth.nearestIndex(84))
        assertEquals(2, MangaStripWidth.nearestIndex(75))
        assertEquals(3, MangaStripWidth.nearestIndex(74))
        assertEquals(3, MangaStripWidth.nearestIndex(0))
        assertEquals(0, MangaStripWidth.nearestIndex(200))
        assertEquals(100, MangaStripWidth.clampPercent(200))
        assertEquals(70, MangaStripWidth.clampPercent(0))
        // 仅条漫（mode=2）生效；分页 0/1 恒 1.0
        assertEquals(0.8f, MangaStripWidth.effectiveFraction(2, 2), 0.0001f)
        assertEquals(1.0f, MangaStripWidth.effectiveFraction(2, 0), 0.0001f)
        assertEquals(1.0f, MangaStripWidth.effectiveFraction(2, 1), 0.0001f)
        assertEquals(1.0f, MangaStripWidth.effectiveFraction(0, 2), 0.0001f)
    }

    // ---- 任务 3 小说字体粗细（档位映射/标题不高于正文一档） ----
    @Test fun novelFontWeightRules() {
        assertEquals("font_weight", NovelFontWeight.PREF_KEY)
        assertEquals(listOf("细", "常规", "中粗", "粗"), NovelFontWeight.LABELS)
        assertEquals(1, NovelFontWeight.DEFAULT_INDEX)
        assertEquals(FontWeight.Light, NovelFontWeight.weightOf(0))
        assertEquals(FontWeight.Normal, NovelFontWeight.weightOf(1))
        assertEquals(FontWeight.Medium, NovelFontWeight.weightOf(2))
        assertEquals(FontWeight.Bold, NovelFontWeight.weightOf(3))
        assertEquals(FontWeight.Normal, NovelFontWeight.weightOf(99))
        assertEquals(FontWeight.Normal, NovelFontWeight.weightOf(-1))
        assertEquals(1, NovelFontWeight.restoreIndex(99))
        assertEquals(1, NovelFontWeight.restoreIndex(-1))
        assertEquals(0, NovelFontWeight.step(0, -1))
        assertEquals(3, NovelFontWeight.step(3, 1))
        assertEquals(2, NovelFontWeight.step(1, 1))
        assertEquals("细", NovelFontWeight.label(0))
        assertEquals("常规", NovelFontWeight.label(1))
        assertEquals("中粗", NovelFontWeight.label(2))
        assertEquals("粗", NovelFontWeight.label(3))
        // 标题字重：正文档位-1 钳下限常规 —— 细/常规->常规，中粗->常规，粗->中粗（标题不粗于正文）
        assertEquals(FontWeight.Normal, NovelFontWeight.titleWeightOf(0))
        assertEquals(FontWeight.Normal, NovelFontWeight.titleWeightOf(1))
        assertEquals(FontWeight.Normal, NovelFontWeight.titleWeightOf(2))
        assertEquals(FontWeight.Medium, NovelFontWeight.titleWeightOf(3))
        assertEquals(FontWeight.Normal, NovelFontWeight.titleWeightOf(99))
        // WEIGHTS 与 LABELS 一一对应
        assertEquals(NovelFontWeight.LABELS.size, NovelFontWeight.WEIGHTS.size)
        assertTrue(NovelFontWeight.weightOf(0) != NovelFontWeight.weightOf(3))
        assertFalse(NovelFontWeight.label(0) == NovelFontWeight.label(3))
    }
}
