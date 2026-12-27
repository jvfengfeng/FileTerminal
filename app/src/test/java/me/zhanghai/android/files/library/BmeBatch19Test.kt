package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.SubtitleToggle
import me.zhanghai.android.files.ui.reader.NovelSideMargin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch19Test {

    // ---- 任务 1 小说左右边距档位纯逻辑 ----
    @Test fun novelSideMarginRules() {
        // 默认中档 22dp（与旧写死口径一致）；非法存量回退默认中档
        assertEquals(1, NovelSideMargin.DEFAULT_INDEX)
        assertEquals(22, NovelSideMargin.DEFAULT_DP)
        assertEquals(NovelSideMargin.DEFAULT_INDEX, NovelSideMargin.restoreIndex(99))
        assertEquals(NovelSideMargin.DEFAULT_INDEX, NovelSideMargin.restoreIndex(-1))
        // 四档 dp：窄 12 / 中 22 / 宽 32 / 特宽 48
        assertEquals(12, NovelSideMargin.dpOf(0))
        assertEquals(22, NovelSideMargin.dpOf(1))
        assertEquals(32, NovelSideMargin.dpOf(2))
        assertEquals(48, NovelSideMargin.dpOf(3))
        assertEquals(22, NovelSideMargin.dpOf(99))
        // 就近恢复：27 等距 22/32 时实现取较低档（严格 < 更新），期望为 1；越界钳到端点
        assertEquals(1, NovelSideMargin.nearestIndex(27))
        assertEquals(1, NovelSideMargin.nearestIndex(17))
        assertEquals(0, NovelSideMargin.nearestIndex(-100))
        assertEquals(3, NovelSideMargin.nearestIndex(1000))
        assertEquals(32, NovelSideMargin.clampDp(30))
        assertEquals(12, NovelSideMargin.clampDp(0))
        // 步进封顶、不回绕
        assertEquals(0, NovelSideMargin.step(0, -1))
        assertEquals(3, NovelSideMargin.step(3, 1))
        assertEquals(2, NovelSideMargin.step(1, 1))
        assertEquals(0, NovelSideMargin.step(2, -5))
        // 文案
        assertEquals("窄", NovelSideMargin.label(0))
        assertEquals("中", NovelSideMargin.label(1))
        assertEquals("宽", NovelSideMargin.label(2))
        assertEquals("特宽", NovelSideMargin.label(3))
        assertEquals("中", NovelSideMargin.label(99))
        assertEquals("side_margin", NovelSideMargin.PREF_KEY)
    }

    // ---- 任务 2 视频字幕开关纯逻辑 ----
    @Test fun subtitleToggleRules() {
        // 缺键默认开（保持旧版有字幕即显示），有存量按值恢复
        assertTrue(SubtitleToggle.restore(false, false))
        assertTrue(SubtitleToggle.restore(false, true))
        assertTrue(SubtitleToggle.restore(true, true))
        assertFalse(SubtitleToggle.restore(true, false))
        assertTrue(SubtitleToggle.next(false))
        assertFalse(SubtitleToggle.next(true))
        assertEquals("字幕开", SubtitleToggle.label(true))
        assertEquals("字幕关", SubtitleToggle.label(false))
        // 显示口径：开关开且有字幕轨才显示；无轨恒不显示
        assertTrue(SubtitleToggle.shouldShow(true, true))
        assertFalse(SubtitleToggle.shouldShow(true, false))
        assertFalse(SubtitleToggle.shouldShow(false, true))
        assertFalse(SubtitleToggle.shouldShow(false, false))
        // 按钮口径：无字幕轨禁用，有轨可用
        assertFalse(SubtitleToggle.isButtonEnabled(false))
        assertTrue(SubtitleToggle.isButtonEnabled(true))
        assertEquals("__subtitle_enabled__", SubtitleToggle.PREF_KEY)
    }

    private fun progressOf(key: String) = MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", value = 3L, extra = null, updatedAt = 1L)

    // ---- 任务 3 批量清除进度计数纯逻辑 ----
    @Test fun batchClearProgressRules() {
        val table = mapOf("f:/a" to progressOf("f:/a"), "f:/b" to progressOf("f:/b"), "v:/c" to progressOf("v:/c"))
        // 实际有进度才计数：无进度条目不计、重复 key 只计一次、空选为 0
        assertEquals(2, BatchClearProgress.countWithProgress(table.keys, listOf("f:/a", "f:/b")))
        assertEquals(1, BatchClearProgress.countWithProgress(table.keys, listOf("f:/a", "f:/missing")))
        assertEquals(1, BatchClearProgress.countWithProgress(table.keys, listOf("f:/a", "f:/a")))
        assertEquals(0, BatchClearProgress.countWithProgress(table.keys, emptyList()))
        assertEquals(0, BatchClearProgress.countWithProgress(table.keys, listOf("f:/missing")))
        assertEquals(3, BatchClearProgress.countWithProgress(table.keys, listOf("f:/a", "v:/c", "f:/b")))
        // 清除后只剩未选条目；无进度条目为 no-op；空表清除为空表
        val after = BatchClearProgress.cleared(table, listOf("f:/a", "v:/c"))
        assertEquals(setOf("f:/b"), after.keys)
        assertEquals(table, BatchClearProgress.cleared(table, listOf("f:/missing")))
        assertEquals(emptyMap<String, MediaProgress>(), BatchClearProgress.cleared(emptyMap(), listOf("f:/a")))
        // 清除进度不影响条目本身（本纯逻辑只动 progress 表，不构造条目变更）
        assertEquals(1, after.size)
        assertTrue(after.containsKey("f:/b"))
    }
}
