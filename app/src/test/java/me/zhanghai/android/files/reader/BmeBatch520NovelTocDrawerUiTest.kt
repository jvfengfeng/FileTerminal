package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第520批：小说阅读器目录抽屉纯逻辑（手工核算）。
// 1) 打开滚动落点：LazyColumn 项为筛选后 visibleIndices，落点须为当前章在可见集中的位置，不在可见集回 -1 跳过。
// 2) 目录行读屏：完整主行 + 状态词（当前/已读/未读），当前态另有 selected 语义。
// 既有口径回归：364 高亮门、384 一基序号与副行次要色、429 空标题回退、499 筛选全量与全角归一、235 后缀去重。
class BmeBatch520NovelTocDrawerUiTest {

    @Test fun visibleScrollTarget520() {
        // 无筛选：位置即全书章号（与旧 chapterIndex 直滚逐值一致）
        assertEquals(2, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1, 2, 3, 4), 2, 5))
        assertEquals(0, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1, 2), 0, 3))
        // 筛选后排位靠前：当前章 4 在可见 [1,4] 中为位置 1（旧直滚 scrollToItem(4) 会越界/滚错行）
        assertEquals(1, ChapterProgress.tocVisibleScrollTarget520(listOf(1, 4), 4, 5))
        assertEquals(0, ChapterProgress.tocVisibleScrollTarget520(listOf(2, 3), 2, 5))
        // 当前章被滤掉：回 -1 跳过滚动
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1), 4, 5))
        // 空可见集/非法章数：回 -1
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(emptyList(), 0, 5))
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0), 0, 0))
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0), 0, -2))
        // 越界当前章钳末章：99 钳 4，末章在可见集位置 1
        assertEquals(1, ChapterProgress.tocVisibleScrollTarget520(listOf(3, 4), 99, 5))
        assertEquals(0, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1), -5, 5))
    }

    @Test fun rowContentDescription520() {
        // 当前行：完整主行（标记+序号+标题+后缀）加，当前
        assertEquals("\u25cf 3 第三章 归来（当前），当前", ChapterProgress.tocRowContentDescription520("\u25cf 3 第三章 归来（当前）", ChapterProgress.State.CURRENT))
        // 已读行：加，已读；主行首尾空格收口
        assertEquals("\u2713 1 第一章 起点（已读），已读", ChapterProgress.tocRowContentDescription520(" \u2713 1 第一章 起点（已读） ", ChapterProgress.State.READ))
        // 未读行：加，未读（无标记无后缀原样）
        assertEquals("4 第四章 未完，未读", ChapterProgress.tocRowContentDescription520("4 第四章 未完", ChapterProgress.State.UNREAD))
        // 长标题完整保留不截断（视觉单行省略、读屏回全文）
        val longLine = "12 第十二章 这是一个非常非常长的章节标题用于验证读屏不截断（已读）"
        assertTrue(ChapterProgress.tocRowContentDescription520(longLine, ChapterProgress.State.READ).startsWith(longLine))
    }

    @Test fun regression364_384_429_499_235() {
        // 364 高亮门与计数
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        // 384 一基序号与副行次要色
        assertEquals("3", ChapterProgress.tocIndexText384(2, 10))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
        assertTrue(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.READ))
        assertFalse(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.UNREAD))
        // 429 空标题回退
        assertEquals("第 3 章", ChapterProgress.tocTitleDisplay429("", 2, 10))
        assertEquals("第一章 起始", ChapterProgress.tocTitleDisplay429(" 第一章 起始 ", 0, 10))
        // 499 筛选全量基集（落点入参同源）
        assertEquals(listOf(0, 1, 2), ChapterFilter.filteredIndices(listOf("甲", "乙", "丙"), ""))
        assertEquals(listOf(1), ChapterFilter.filteredIndices(listOf("甲", "乙", "丙"), "乙"))
        // 235 标记与后缀、label 三态
        assertEquals("✓ ", ChapterProgress.marker(ChapterProgress.State.READ))
        assertEquals("● ", ChapterProgress.marker(ChapterProgress.State.CURRENT))
        assertEquals("已读", ChapterProgress.label(ChapterProgress.State.READ))
        assertEquals("当前", ChapterProgress.label(ChapterProgress.State.CURRENT))
        assertEquals("未读", ChapterProgress.label(ChapterProgress.State.UNREAD))
        assertEquals("（已读）", ChapterProgress.suffixText(ChapterProgress.State.READ))
    }
}
