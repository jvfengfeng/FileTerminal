package me.zhanghai.android.files.reader

import me.zhanghai.android.files.library.NovelBookmark
import me.zhanghai.android.files.library.NovelBookmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第203批：小说分章与 EPUB 标题纯逻辑单测（断言手工复算）。
class BmeBatch203NovelBoundaryTest {

    @Test fun proseSentenceLinesNotHeadings() {
        // 手工复算：含句号或句末标点收尾的正文句行不作标题；无标点的标题行照常命中
        assertTrue(ChapterSplitGuard.isProseSentenceLine("第一章他就死了。"))
        assertTrue(ChapterSplitGuard.isProseSentenceLine("第三章：决战开始，他拿起了剑。"))
        assertFalse(ChapterSplitGuard.isProseSentenceLine("第一章 开始"))
        assertFalse(ChapterSplitGuard.isProseSentenceLine("第2节课老师讲了函数"))
        assertFalse(ChapterSplitGuard.isChapterHeadingLine("第一章他就死了。"))
        assertTrue(ChapterSplitGuard.isChapterHeadingLine("第一章 开始"))
        assertTrue(ChapterSplitGuard.isChapterHeadingLine("第二章 继续"))
        // 正文句行留在正文内：仍是一章，正文含该行
        val text = "第一章 开始\n第一章他就死了。\n第二章 继续\n正文二".toByteArray(Charsets.UTF_8)
        val book = TxtBook("示例", text)
        assertEquals(2, book.chapterCount)
        assertTrue(book.chapterText(0).contains("第一章他就死了"))
        assertEquals("正文二", book.chapterText(1))
    }

    @Test fun epubTitleRulesResolveAndUniqueFallback() {
        // 手工复算：百分号解码、相对解析与去 fragment
        assertEquals("chap 1.html", EpubTitleRules.percentDecode("chap%201.html"))
        assertEquals("中文.html", EpubTitleRules.percentDecode("%E4%B8%AD%E6%96%87.html"))
        assertEquals("a/ch1.html", EpubTitleRules.resolveRef("a", "ch1.html#s1"))
        assertEquals("ch1.html", EpubTitleRules.resolveRef("a", "../ch1.html"))
        assertEquals("x/y.html", EpubTitleRules.resolveRef("", "x/y.html"))
        // 同名 basename 跨目录：完整路径键精确命中各归各题，不串题
        val full = mapOf("a/ch1.html" to "甲章", "b/ch1.html" to "乙章")
        assertEquals("甲章", EpubTitleRules.titleFor(full, "a/ch1.html", "ch1.html"))
        assertEquals("乙章", EpubTitleRules.titleFor(full, "b/ch1.html", "ch1.html"))
        // basename 兜底仅唯一时用；同名两条则不猜（回落标题缺省口径）
        val only = mapOf("a/ch9.html" to "第九章")
        assertEquals("第九章", EpubTitleRules.titleFor(only, "missing/ch9.html", "ch9.html"))
        assertEquals(null, EpubTitleRules.titleFor(full, "missing/ch1.html", "ch1.html"))
    }

    @Test fun anchoredFractionParagraphAnchored() {
        // 手工复算：(base + (para+0.5)/count) / 2 钳制；无段落信息回落 base
        fun bm(frac: Float, para: Int) = NovelBookmark(0, frac, para, 0L, "")
        assertEquals(0.0625f, NovelBookmarks.anchoredFraction(bm(0f, 0), 4), 0.0001f)
        assertEquals(0.9375f, NovelBookmarks.anchoredFraction(bm(1f, 3), 4), 0.0001f)
        assertEquals(0.6875f, NovelBookmarks.anchoredFraction(bm(0.5f, 9), 4), 0.0001f)
        assertEquals(0.5f, NovelBookmarks.anchoredFraction(bm(0.5f, -1), 4), 0.0001f)
        assertEquals(0.5f, NovelBookmarks.anchoredFraction(bm(0.5f, 2), 0), 0.0001f)
    }
}
