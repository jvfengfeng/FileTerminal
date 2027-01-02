package me.zhanghai.android.files.reader

import me.zhanghai.android.files.viewer.text.TextEncodingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第547批：小说目录搜索界面 UI 复查纯逻辑（手工核算）。
// 1) ChapterFilter.tocNoHit*: 目录空命中视觉 40 字上限（同 436）、读屏完整归一化词；空词回无括号句。
// 2) FullTextSearch.noHitContentDescription547：全文无命中读屏完整词整句，视觉仍走 436 截断。
// 3) ChapterProgress.tocHeaderContentDescription547：目录头行全文 trim 整句读屏。
// 既有口径回归：520 落点/行读屏、537 命中行/计数、499 全角归一过滤、436 视觉截断。
class BmeBatch547NovelTocSearchUiTest {

    @Test fun tocNoHitText547() {
        // 短词逐值：归一化后拼「没有匹配「词」的章节」
        assertEquals("没有匹配「星星」的章节", ChapterFilter.tocNoHitText547("星星"))
        assertEquals("没有匹配「星星」的章节", ChapterFilter.tocNoHitText547("  星星  "))
        // 空词/null/空白回无括号句（空筛选不走此行，仅防御）
        assertEquals("没有匹配的章节", ChapterFilter.tocNoHitText547(""))
        assertEquals("没有匹配的章节", ChapterFilter.tocNoHitText547(null))
        assertEquals("没有匹配的章节", ChapterFilter.tocNoHitText547("   "))
        // 40 字不截、41 字截为前39+…（与 436 同口径，手工核算长度）
        val kw40 = "x".repeat(40)
        assertEquals("没有匹配「" + kw40 + "」的章节", ChapterFilter.tocNoHitText547(kw40))
        val kw41 = "y".repeat(41)
        val shown41 = "y".repeat(39) + "…"
        assertEquals("没有匹配「" + shown41 + "」的章节", ChapterFilter.tocNoHitText547(kw41))
        // 全角归一后拼装（499 口径）：全角第１章 -> 半角第1章
        assertEquals("没有匹配「第1章」的章节", ChapterFilter.tocNoHitText547("第１章"))
    }

    @Test fun tocNoHitContentDescription547() {
        // 读屏完整词不截断
        assertEquals("没有匹配「星星」的章节", ChapterFilter.tocNoHitContentDescription547("星星"))
        val kw60 = "z".repeat(60)
        assertEquals("没有匹配「" + kw60 + "」的章节", ChapterFilter.tocNoHitContentDescription547(kw60))
        // 视觉截断与读屏完整分工：同长词视觉以…收尾、读屏保留全词
        assertTrue(ChapterFilter.tocNoHitText547(kw60).contains("…"))
        assertFalse(ChapterFilter.tocNoHitContentDescription547(kw60).contains("…"))
        // 空词口径与视觉一致
        assertEquals("没有匹配的章节", ChapterFilter.tocNoHitContentDescription547(""))
        assertEquals("没有匹配的章节", ChapterFilter.tocNoHitContentDescription547(null))
        // 全角归一读屏同源（499）
        assertEquals("没有匹配「第1章」的章节", ChapterFilter.tocNoHitContentDescription547(" 第１章 "))
    }

    @Test fun noHitContentDescription547() {
        // 全文无命中读屏：完整归一化（trim）词整句
        assertEquals("没有找到「星星」", FullTextSearch.noHitContentDescription547("星星"))
        assertEquals("没有找到「星星」", FullTextSearch.noHitContentDescription547("  星星  "))
        // 空词回无括号句（未搜不走此行，仅防御）
        assertEquals("没有找到内容", FullTextSearch.noHitContentDescription547(""))
        assertEquals("没有找到内容", FullTextSearch.noHitContentDescription547(null))
        assertEquals("没有找到内容", FullTextSearch.noHitContentDescription547("   "))
        // 长词读屏完整、视觉 436 截断分工（同长词两口并存）
        val kw50 = "q".repeat(50)
        assertEquals("没有找到「" + kw50 + "」", FullTextSearch.noHitContentDescription547(kw50))
        assertEquals("没有找到「" + "q".repeat(39) + "…」", TextEncodingRules.searchNoHitText436(kw50))
    }

    @Test fun tocHeaderContentDescription547() {
        // 头行全文 trim 整句
        val header = "全书约 12000 字 · 预计 24 分钟 · 剩余 12 分钟 · 本章预计 2 分钟"
        assertEquals(header, ChapterProgress.tocHeaderContentDescription547(header))
        assertEquals(header, ChapterProgress.tocHeaderContentDescription547("  " + header + "  "))
        // 空/null回空串
        assertEquals("", ChapterProgress.tocHeaderContentDescription547(null))
        assertEquals("", ChapterProgress.tocHeaderContentDescription547(""))
        assertEquals("", ChapterProgress.tocHeaderContentDescription547("   "))
        // 内部空白原样保留不折叠（同源整句）
        assertEquals("全书约 1 字", ChapterProgress.tocHeaderContentDescription547("全书约 1 字"))
    }

    @Test fun regression520_537_499_436() {
        // 520 落点与行读屏不变
        assertEquals(1, ChapterProgress.tocVisibleScrollTarget520(listOf(1, 4), 4, 5))
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1), 4, 5))
        assertEquals("● 3 第三章 归来（当前），当前", ChapterProgress.tocRowContentDescription520("● 3 第三章 归来（当前）", ChapterProgress.State.CURRENT))
        // 537 命中行与计数不变
        val hit = FullTextSearch.Hit(0, "第一章 起始", 0, 0f, "他推开门")
        assertEquals("第一章 起始，他推开门", FullTextSearch.hitRowContentDescription537(hit))
        assertEquals("找到 3 项", FullTextSearch.hitCountLine537(3, false))
        assertEquals("找到 200 项（已达上限 200 条，仅显示前 200 条）", FullTextSearch.hitCountLine537(200, true))
        // 499 全角归一过滤不变（无命中判定基集）
        assertEquals(listOf(1), ChapterFilter.filteredIndices(listOf("第一章", "第1章 归来"), "第１章"))
        assertEquals(listOf(0, 1, 2), ChapterFilter.filteredIndices(listOf("甲", "乙", "丙"), ""))
        // 436 视觉截断不变
        assertEquals("没有找到「星星」", TextEncodingRules.searchNoHitText436("星星"))
        assertEquals("没有找到「」", TextEncodingRules.searchNoHitText436(""))
        val capped41 = TextEncodingRules.searchNoHitText436("y".repeat(41))
        assertTrue(capped41.endsWith("…」"))
        assertFalse(capped41.contains("y".repeat(41)))
    }
}
