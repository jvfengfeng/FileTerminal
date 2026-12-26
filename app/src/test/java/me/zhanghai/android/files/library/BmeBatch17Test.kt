package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoAutoNext
import me.zhanghai.android.files.ui.player.VideoLoop
import me.zhanghai.android.files.ui.player.VideoPlayMode
import me.zhanghai.android.files.ui.reader.FirstLineIndent
import me.zhanghai.android.files.ui.reader.MangaStripSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch17Test {

    // ---- 任务 1 条漫页间距档位钳制纯逻辑 ----
    @Test fun mangaStripSpacingRules() {
        assertEquals(MangaStripSpacing.DEFAULT_INDEX, MangaStripSpacing.restoreIndex(99))
        assertEquals(MangaStripSpacing.DEFAULT_INDEX, MangaStripSpacing.restoreIndex(-1))
        assertEquals(4, MangaStripSpacing.dpOf(MangaStripSpacing.DEFAULT_INDEX))
        assertEquals(0, MangaStripSpacing.dpOf(0))
        assertEquals(32, MangaStripSpacing.dpOf(4))
        assertEquals(0, MangaStripSpacing.step(0, -1))
        assertEquals(MangaStripSpacing.LEVELS_DP.size - 1, MangaStripSpacing.step(MangaStripSpacing.LEVELS_DP.size - 1, 1))
        assertEquals(3, MangaStripSpacing.step(1, 2))
        assertEquals(2, MangaStripSpacing.nearestIndex(12))
        assertEquals(0, MangaStripSpacing.nearestIndex(-100))
        assertEquals(4, MangaStripSpacing.nearestIndex(1000))
        assertEquals(8, MangaStripSpacing.clampDp(9))
        assertEquals("4dp", MangaStripSpacing.label(1))
        // 仅条漫应用；分页恒 0
        assertEquals(16, MangaStripSpacing.effectiveDp(3, 2))
        assertEquals(0, MangaStripSpacing.effectiveDp(3, 0))
        assertEquals(0, MangaStripSpacing.effectiveDp(3, 1))
    }

    // ---- 任务 2 小说首行缩进开关纯逻辑 ----
    @Test fun firstLineIndentRules() {
        // 缺键默认关；存量按值恢复
        assertFalse(FirstLineIndent.restore(false, true))
        assertFalse(FirstLineIndent.restore(false, false))
        assertTrue(FirstLineIndent.restore(true, true))
        assertFalse(FirstLineIndent.restore(true, false))
        assertTrue(FirstLineIndent.next(false))
        assertFalse(FirstLineIndent.next(true))
        assertEquals("开", FirstLineIndent.label(true))
        assertEquals("关", FirstLineIndent.label(false))
        // 开：非空段加两全角空格；已缩进不重复；空/纯空白不加；关：原样
        assertEquals("　　甲乙", FirstLineIndent.applyText("甲乙", true))
        assertEquals("　　甲乙", FirstLineIndent.applyText("　　甲乙", true))
        assertEquals("", FirstLineIndent.applyText("", true))
        assertEquals("  ", FirstLineIndent.applyText("  ", true))
        assertEquals("甲乙", FirstLineIndent.applyText("甲乙", false))
        // 段内第二行不缩进（仅文本首部加前缀）
        assertEquals("　　甲\n乙", FirstLineIndent.applyText("甲\n乙", true))
    }

    // ---- 任务 3 视频连播与单曲循环互斥纯逻辑 ----
    @Test fun videoAutoNextRules() {
        // 连播缺键默认开（保持旧版自动连播），有存量按值恢复
        assertTrue(VideoAutoNext.restore(false, false))
        assertTrue(VideoAutoNext.restore(false, true))
        assertTrue(VideoAutoNext.restore(true, true))
        assertFalse(VideoAutoNext.restore(true, false))
        // 三态互斥收敛：循环优先
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(autoNext = true, loopOne = true))
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(autoNext = false, loopOne = true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(autoNext = true, loopOne = false))
        assertEquals(VideoPlayMode.OFF, VideoAutoNext.effectiveMode(autoNext = false, loopOne = false))
        // 开启一侧关闭另一侧
        assertFalse(VideoAutoNext.loopAfterEnablingAutoNext())
        assertFalse(VideoAutoNext.autoNextAfterEnablingLoop())
        // 播完切下一集：仅 AUTO_NEXT 且有下一集
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 2, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.OFF, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.LOOP_ONE, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 1))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, -1, 3))
        // 文案互异且与既有循环文案一致
        assertEquals("自动连播", VideoAutoNext.modeLabel(VideoPlayMode.AUTO_NEXT))
        assertEquals("单曲循环", VideoAutoNext.modeLabel(VideoPlayMode.LOOP_ONE))
        assertEquals(VideoLoop.LABEL_ON, VideoAutoNext.modeLabel(VideoPlayMode.LOOP_ONE))
        assertEquals("__video_auto_next__", VideoAutoNext.PREF_KEY)
    }
}
