package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaAutoPage
import me.zhanghai.android.files.ui.reader.ReaderBrightness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch20Test {

    // ---- 任务 1 漫画自动翻页纯逻辑 ----
    @Test fun mangaAutoPageRules() {
        // 开关缺键默认关，有存量按值恢复
        assertFalse(MangaAutoPage.restoreEnabled(false, true))
        assertFalse(MangaAutoPage.restoreEnabled(false, false))
        assertTrue(MangaAutoPage.restoreEnabled(true, true))
        assertFalse(MangaAutoPage.restoreEnabled(true, false))
        assertTrue(MangaAutoPage.nextEnabled(false))
        assertFalse(MangaAutoPage.nextEnabled(true))
        assertEquals("自动翻页开", MangaAutoPage.enabledLabel(true))
        assertEquals("自动翻页关", MangaAutoPage.enabledLabel(false))
        // 间隔档位 3/5/8/12/20 秒，默认 5 秒；非法回退默认
        assertEquals(1, MangaAutoPage.DEFAULT_INDEX)
        assertEquals(5, MangaAutoPage.DEFAULT_SEC)
        assertEquals(MangaAutoPage.DEFAULT_INDEX, MangaAutoPage.restoreIndex(99))
        assertEquals(MangaAutoPage.DEFAULT_INDEX, MangaAutoPage.restoreIndex(-1))
        assertEquals(3, MangaAutoPage.secondsOf(0))
        assertEquals(5, MangaAutoPage.secondsOf(1))
        assertEquals(8, MangaAutoPage.secondsOf(2))
        assertEquals(12, MangaAutoPage.secondsOf(3))
        assertEquals(20, MangaAutoPage.secondsOf(4))
        assertEquals(5, MangaAutoPage.secondsOf(99))
        assertEquals(0, MangaAutoPage.step(0, -1))
        assertEquals(4, MangaAutoPage.step(4, 1))
        assertEquals(2, MangaAutoPage.step(1, 1))
        assertEquals("3秒", MangaAutoPage.label(0))
        assertEquals("20秒", MangaAutoPage.label(4))
        assertEquals("5秒", MangaAutoPage.label(99))
        // 推进口径：开+分页+非末页+未暂停才推进
        assertTrue(MangaAutoPage.shouldAdvance(true, 0, 0, 10, false))
        assertTrue(MangaAutoPage.shouldAdvance(true, 1, 8, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(false, 0, 0, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 2, 0, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 0, 9, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 0, 5, 10, true))
        assertFalse(MangaAutoPage.shouldAdvance(true, 0, 0, 0, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 0, -1, 10, false))
        assertEquals("auto_page_enabled", MangaAutoPage.PREF_KEY_ENABLED)
        assertEquals("auto_page_interval_index", MangaAutoPage.PREF_KEY_INTERVAL)
    }

    // ---- 任务 2 批量备注纯逻辑（与单条 EntryNotes 同口径） ----
    @Test fun batchNoteRules() {
        assertEquals("你好", BatchNote.normalize("  你好  "))
        assertEquals("", BatchNote.normalize(null))
        assertEquals("", BatchNote.normalize("   "))
        assertEquals(200, BatchNote.normalize("x".repeat(300)).length)
        assertTrue(BatchNote.isClear(""))
        assertTrue(BatchNote.isClear(null))
        assertFalse(BatchNote.isClear("备注"))
        // 变更判定：规范化后比较（当前值含空白与目标等价时不算变更）
        assertTrue(BatchNote.wouldChange("", "新备注"))
        assertFalse(BatchNote.wouldChange("备注", "  备注  "))
        assertTrue(BatchNote.wouldChange("旧", ""))
        assertFalse(BatchNote.wouldChange("", ""))
        assertFalse(BatchNote.wouldChange("", null))
        // 变更计数：空批 0、全相同 0、混合只计变化、清除只计非空
        assertEquals(0, BatchNote.changedCount(emptyList(), "x"))
        assertEquals(0, BatchNote.changedCount(listOf("a", "a"), "a"))
        assertEquals(2, BatchNote.changedCount(listOf("", "a", "b"), "a"))
        assertEquals(2, BatchNote.changedCount(listOf("a", "", "b"), ""))
        // 超长当前值先规范化截断（300->200 个 a），与同为 200 个 a 的目标相等 -> 不算变更；目标不同则变更
        assertEquals(0, BatchNote.changedCount(listOf("a".repeat(300)), "a".repeat(200)))
        assertEquals(1, BatchNote.changedCount(listOf("a".repeat(300)), "b"))
    }

    // ---- 任务 3 阅读亮度档位纯逻辑 ----
    @Test fun readerBrightnessRules() {
        // 默认跟随系统（-1）；非法回退跟随系统
        assertEquals(0, ReaderBrightness.DEFAULT_INDEX)
        assertEquals(ReaderBrightness.DEFAULT_INDEX, ReaderBrightness.restoreIndex(99))
        assertEquals(ReaderBrightness.DEFAULT_INDEX, ReaderBrightness.restoreIndex(-1))
        assertEquals(4, ReaderBrightness.restoreIndex(4))
        // 文案与亮度值：跟随系统 -1 / 低 0.25 / 中 0.5 / 高 0.8 / 最亮 1.0
        assertEquals("跟随系统", ReaderBrightness.label(0))
        assertEquals("低", ReaderBrightness.label(1))
        assertEquals("中", ReaderBrightness.label(2))
        assertEquals("高", ReaderBrightness.label(3))
        assertEquals("最亮", ReaderBrightness.label(4))
        assertEquals("跟随系统", ReaderBrightness.label(99))
        assertEquals(-1f, ReaderBrightness.valueOf(0), 0.0001f)
        assertEquals(0.25f, ReaderBrightness.valueOf(1), 0.0001f)
        assertEquals(0.5f, ReaderBrightness.valueOf(2), 0.0001f)
        assertEquals(0.8f, ReaderBrightness.valueOf(3), 0.0001f)
        assertEquals(1.0f, ReaderBrightness.valueOf(4), 0.0001f)
        assertEquals(-1f, ReaderBrightness.valueOf(99), 0.0001f)
        assertTrue(ReaderBrightness.isSystem(0))
        assertTrue(ReaderBrightness.isSystem(99))
        assertFalse(ReaderBrightness.isSystem(2))
        // 循环切换：跟随系统->低->...->最亮->跟随系统
        assertEquals(1, ReaderBrightness.next(0))
        assertEquals(4, ReaderBrightness.next(3))
        assertEquals(0, ReaderBrightness.next(4))
        assertEquals(1, ReaderBrightness.next(99))
        // 退出恢复恒跟随系统
        assertEquals(-1f, ReaderBrightness.exitValue(), 0.0001f)
        assertEquals("brightness", ReaderBrightness.PREF_KEY)
    }
}
