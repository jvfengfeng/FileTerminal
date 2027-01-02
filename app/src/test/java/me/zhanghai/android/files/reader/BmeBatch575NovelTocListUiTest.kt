
package me.zhanghai.android.files.reader

import me.zhanghai.android.files.library.ChapterWordCount
import me.zhanghai.android.files.ui.ImeConfirmPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第575批：小说阅读器章节列表（目录）界面 UI 复查纯逻辑（手工核算）。
// 1) ChapterProgress.tocRowContentDescription575：目录行读屏整句并入字数副行（容器一条描述）。
// 2) 目录搜索字段双轨核查：IME 组合期字段保留 pending、提交同步 catalogQuery 走既有 shouldCommit 门，本批不虚构改动（以 ImeConfirmPolicy 回归锁口径）。
// 既有口径回归：520 行读屏/落点、364 高亮门、384 序号与副行次要色、429 空标题回退、235 后缀去重、ChapterWordCount 字数口径。
class BmeBatch575NovelTocListUiTest {

    @Test fun rowFullDesc575() {
        // 当前行：主行整句（520）+，+字数副行（可见副行同源）
        assertEquals("\u25cf 3 第三章 归来（当前），当前，（0.8 千字）", ChapterProgress.tocRowContentDescription575("\u25cf 3 第三章 归来（当前）", ChapterProgress.State.CURRENT, "（0.8 千字）"))
        // 已读行：主行整句 +，+字数副行
        assertEquals("\u2713 1 第一章 起点（已读），已读，（123 字）", ChapterProgress.tocRowContentDescription575(" \u2713 1 第一章 起点（已读） ", ChapterProgress.State.READ, "（123 字）"))
        // 空副行（空串/null/空白）：回 520 主行整句原样（未读行无副行场景）
        assertEquals("4 第四章 未完，未读", ChapterProgress.tocRowContentDescription575("4 第四章 未完", ChapterProgress.State.UNREAD, ""))
        assertEquals("4 第四章 未完，未读", ChapterProgress.tocRowContentDescription575("4 第四章 未完", ChapterProgress.State.UNREAD, null))
        assertEquals("4 第四章 未完，未读", ChapterProgress.tocRowContentDescription575("4 第四章 未完", ChapterProgress.State.UNREAD, "  "))
    }

    @Test fun regression520_364_384_429_235() {
        // 520：主行整句本体不变（575 只在其后叠加副行尾缀，空副行与 520 逐值一致）
        assertEquals("\u25cf 3 第三章 归来（当前），当前", ChapterProgress.tocRowContentDescription520("\u25cf 3 第三章 归来（当前）", ChapterProgress.State.CURRENT))
        assertEquals(ChapterProgress.tocRowContentDescription520("4 第四章 未完", ChapterProgress.State.UNREAD), ChapterProgress.tocRowContentDescription575("4 第四章 未完", ChapterProgress.State.UNREAD, ""))
        // 520：落点本体不变
        assertEquals(1, ChapterProgress.tocVisibleScrollTarget520(listOf(1, 4), 4, 5))
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1), 4, 5))
        // 364：高亮门本体不变
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        // 384：一基序号与副行次要色本体不变
        assertEquals("3", ChapterProgress.tocIndexText384(2, 10))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
        assertTrue(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.READ))
        assertFalse(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.UNREAD))
        // 429：空标题回退本体不变
        assertEquals("第 3 章", ChapterProgress.tocTitleDisplay429("", 2, 10))
        assertEquals("第一章 起始", ChapterProgress.tocTitleDisplay429(" 第一章 起始 ", 0, 10))
        // 235：标记与后缀本体不变
        assertEquals("\u2713 ", ChapterProgress.marker(ChapterProgress.State.READ))
        assertEquals("\u25cf ", ChapterProgress.marker(ChapterProgress.State.CURRENT))
        assertEquals("（当前）", ChapterProgress.suffixText(ChapterProgress.State.CURRENT))
    }

    @Test fun regressionWordCount_ime() {
        // ChapterWordCount：字数口径本体不变（副行尾缀来源）
        assertEquals("（123 字）", ChapterWordCount.suffix(0, 10, 123L))
        assertEquals("（0.8 千字）", ChapterWordCount.suffix(0, 10, 800L))
        assertEquals("", ChapterWordCount.suffix(0, 0, 123L))
        assertEquals("", ChapterWordCount.suffix(10, 10, 123L))
        assertEquals("800 字", ChapterWordCount.format(800L))
        assertEquals("0 字", ChapterWordCount.format(-5L))
        // ImeConfirmPolicy：组合期不提交、非组合提交（目录搜索字段双轨门本体不变）
        assertFalse(ImeConfirmPolicy.shouldCommitSearchText(true))
        assertTrue(ImeConfirmPolicy.shouldCommitSearchText(false))
    }
}
