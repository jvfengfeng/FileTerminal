package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.ChapterProgress
import me.zhanghai.android.files.reader.MangaPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch13Test {

    // ---- 任务 1 小说章节进度标记纯逻辑 ----
    @Test fun chapterProgressRules() {
        // current=第3章(索引2)：0,1 已读、2 当前、3+ 未读
        assertEquals(ChapterProgress.State.READ, ChapterProgress.stateOf(0, 2, 10))
        assertEquals(ChapterProgress.State.READ, ChapterProgress.stateOf(1, 2, 10))
        assertEquals(ChapterProgress.State.CURRENT, ChapterProgress.stateOf(2, 2, 10))
        assertEquals(ChapterProgress.State.UNREAD, ChapterProgress.stateOf(3, 2, 10))
        assertEquals(ChapterProgress.State.UNREAD, ChapterProgress.stateOf(9, 2, 10))
        // 首章即当前、末章后无已读误判；越界钳制
        assertEquals(ChapterProgress.State.CURRENT, ChapterProgress.stateOf(0, 0, 5))
        assertEquals(ChapterProgress.State.UNREAD, ChapterProgress.stateOf(1, 0, 5))
        assertEquals(ChapterProgress.State.READ, ChapterProgress.stateOf(0, 99, 5))
        assertEquals(ChapterProgress.State.CURRENT, ChapterProgress.stateOf(99, 99, 5))
        assertEquals(ChapterProgress.State.UNREAD, ChapterProgress.stateOf(0, 0, 0))
        // 标记与文案
        assertEquals("✓ ", ChapterProgress.marker(ChapterProgress.State.READ))
        assertEquals("● ", ChapterProgress.marker(ChapterProgress.State.CURRENT))
        assertEquals("", ChapterProgress.marker(ChapterProgress.State.UNREAD))
        assertEquals("已读", ChapterProgress.label(ChapterProgress.State.READ))
        assertEquals("当前", ChapterProgress.label(ChapterProgress.State.CURRENT))
        // 百分比：已过章节/总数（第一章 0%）
        assertEquals(0, ChapterProgress.percent(0, 10))
        assertEquals(20, ChapterProgress.percent(2, 10))
        assertEquals(90, ChapterProgress.percent(9, 10))
        assertEquals(0, ChapterProgress.percent(0, 0))
        // 越界 current 钳到最后一章(4)：4*100/5=80（当前章不计入已读，与 percent(9,10)=90 同口径）
        assertEquals(80, ChapterProgress.percent(99, 5))
        assertTrue(ChapterProgress.percent(99, 5) in 0..100)
    }

    // ---- 任务 2 漫画页码输入跳转纯逻辑 ----
    @Test fun mangaPageJumpRules() {
        assertEquals(9, MangaPaging.pageFromInput("10", 20))
        assertEquals(0, MangaPaging.pageFromInput("1", 20))
        assertEquals(0, MangaPaging.pageFromInput("0", 20))
        assertEquals(0, MangaPaging.pageFromInput("-5", 20))
        assertEquals(19, MangaPaging.pageFromInput("999", 20))
        assertEquals(4, MangaPaging.pageFromInput(" 5 ", 20))
        assertNull(MangaPaging.pageFromInput("", 20))
        assertNull(MangaPaging.pageFromInput("abc", 20))
        assertNull(MangaPaging.pageFromInput(null, 20))
        assertNull(MangaPaging.pageFromInput("5", 0))
        assertEquals(1, MangaPaging.displayPage(0, 20))
        assertEquals(20, MangaPaging.displayPage(19, 20))
        assertEquals(1, MangaPaging.displayPage(0, 0))
        assertEquals(20, MangaPaging.displayPage(999, 20))
        // 与滑条口径一致：输入第 N 页 <=> 滑条值 N
        assertEquals(MangaPaging.pageFromSlider(7f, 20), MangaPaging.pageFromInput("7", 20))
    }

    // ---- 任务 3 批量标签纯逻辑 ----
    @Test fun batchTagsRules() {
        // 解析：逗号/中文逗号/顿号/空格分隔、去空白
        assertEquals(listOf("a", "b", "c", "d"), BatchTags.parseInput("a,b，c、d"))
        assertEquals(listOf("a", "b"), BatchTags.parseInput(" a  b "))
        assertEquals(emptyList<String>(), BatchTags.parseInput(""))
        assertEquals(emptyList<String>(), BatchTags.parseInput(null))
        // 规范化：小写、trim、去重保序、单标签 24 截断、最多 8 个
        assertEquals(listOf("fav", "new"), BatchTags.normalizeAll(listOf(" Fav ", "fav", "NEW", "")))
        assertEquals(24, BatchTags.normalizeOne("x".repeat(40)).length)
        assertEquals(8, BatchTags.normalizeAll((1..20).map { "t$it" }).size)
        // 添加并集 + 上限截断保序（已有优先）
        assertEquals(listOf("a", "b", "c"), BatchTags.added(listOf("a", "b"), listOf("B", "c")))
        assertEquals(8, BatchTags.added((1..8).map { "t$it" }, listOf("new")).size)
        assertTrue("new" !in BatchTags.added((1..8).map { "t$it" }, listOf("new")))
        // 移除差集（规范化后比较）
        assertEquals(listOf("a", "c"), BatchTags.removed(listOf("a", "B", "c"), listOf(" b ")))
        assertEquals(listOf("a"), BatchTags.removed(listOf("a"), listOf("zzz")))
        assertEquals(emptyList<String>(), BatchTags.removed(null, listOf("a")))
        // 与既有 normalizeTags 口径一致（单测里直接比对纯函数结果）
        assertEquals(BatchTags.normalizeAll(listOf("A", "b", "A")), BatchTags.normalizeAll(listOf("a", "B")))
    }
}
