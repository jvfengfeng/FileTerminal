package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch125ChapterGuardTest {

    @Test fun parenthesizedLinesAreNotHeadings() {
        assertTrue(ChapterSplitGuard.isParenthesizedLine("（第一章的说明）"))
        assertTrue(ChapterSplitGuard.isParenthesizedLine("(引用行)"))
        assertTrue(ChapterSplitGuard.isParenthesizedLine("【注】第一章"))
        assertFalse(ChapterSplitGuard.isParenthesizedLine("第一章 开始"))
        assertFalse(ChapterSplitGuard.isChapterHeadingLine("（第一章 开始）"))
        assertTrue(ChapterSplitGuard.isChapterHeadingLine("第一章 开始"))
        assertFalse(ChapterSplitGuard.isChapterHeadingLine(""))
        assertFalse(ChapterSplitGuard.isChapterHeadingLine("第" + "一".repeat(50)))
    }

    @Test fun txtBookSkipsParenthesizedHeadingLine() {
        // 正文里的括号说明行不切章：仍是一章，第一章正文含该行
        val text = "第一章 开始\n正文一\n（第一章背景说明）\n背景行\n第二章 继续\n正文二".toByteArray(Charsets.UTF_8)
        val book = TxtBook("示例", text)
        assertEquals(2, book.chapterCount)
        assertEquals("第一章 开始", book.chapterTitle(0))
        assertTrue(book.chapterText(0).contains("背景行"))
        assertEquals("正文二", book.chapterText(1))
    }

    @Test fun utf16NoBomHeuristic() {
        // 无 BOM UTF-16LE 中文样本：前 64 字节全为“低位非零、高位零或汉字高位”——用纯 ASCII+汉字构造端序明确样本
        // "ab" 的 UTF-16LE = 61 00 62 00，满足 LE 单侧零分布
        val le = "abcdabcd".toByteArray(Charsets.UTF_16LE)
        assertTrue(looksLikeUtf16WithoutBom(le))
        val be = "abcdabcd".toByteArray(Charsets.UTF_16BE)
        assertTrue(looksLikeUtf16WithoutBom(be))
        // UTF-8/GBK 常见样本不命中
        assertFalse(looksLikeUtf16WithoutBom("abcdabcd".toByteArray(Charsets.UTF_8)))
        assertFalse(looksLikeUtf16WithoutBom(ByteArray(0)))
        assertFalse(looksLikeUtf16WithoutBom(byteArrayOf(0x61, 0x00)))
        assertEquals("abcdabcd", decodeText(le))
        assertEquals("abcdabcd", decodeText(be))
    }

    @Test fun noChapterSingleChunkAndEmptyChapterKept() {
        // 无标题整本一章（4000 字分块属既有口径）：短文本单章
        val book = TxtBook("无章书", "只有正文没有标题行".toByteArray(Charsets.UTF_8))
        assertEquals(1, book.chapterCount)
        assertEquals("正文一", TxtBook("t", "正文一".toByteArray(Charsets.UTF_8)).chapterText(0))
        // 连续两标题间无正文：空章节保留（目录与正文对位，不合并吞章）
        val text2 = "第一章 空\n第二章 有\n正文二".toByteArray(Charsets.UTF_8)
        val book2 = TxtBook("示例", text2)
        assertEquals(2, book2.chapterCount)
        assertEquals("", book2.chapterText(0))
        assertEquals("正文二", book2.chapterText(1))
    }
}
