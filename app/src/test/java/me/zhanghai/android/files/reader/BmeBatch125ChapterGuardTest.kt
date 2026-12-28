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
        // CI #224 手工复算字节（端序明确、构造无误）："abcdabcd" UTF-16LE = 61 00 62 00 63 00 64 00 x2（16B，8 对单侧零）；
        // UTF-16BE = 00 61 00 62 00 63 00 64 x2。纯 ASCII 的 UTF-16 字节能通过严格 UTF-8（0x00 合法），
        // 故 decodeText 须在一级判据先行拦截，否则必回 "a?b?c?d?..."（原失败形）。
        val le = "abcdabcd".toByteArray(Charsets.UTF_16LE)
        assertTrue(looksLikeUtf16WithoutBom(le))
        val be = "abcdabcd".toByteArray(Charsets.UTF_16BE)
        assertTrue(looksLikeUtf16WithoutBom(be))
        assertEquals("abcdabcd", decodeText(le))
        assertEquals("abcdabcd", decodeText(be))
        // 汉字无 BOM UTF-16（高字节 0x4E-0x9F 非零，旧单侧零判据漏判，靠二级码位区间判据）：
        // "中文测试中文测试" UTF-16LE = 2D 4E 87 65 4B 6D D5 8B x2（16B，须 >=8 对），BE 反序；严格 UTF-8 必失败才走兜底。
        val cnLe = "中文测试中文测试".toByteArray(Charsets.UTF_16LE)
        val cnBe = "中文测试中文测试".toByteArray(Charsets.UTF_16BE)
        assertTrue(looksLikeUtf16WithoutBom(cnLe))
        assertTrue(looksLikeUtf16WithoutBom(cnBe))
        assertEquals("中文测试中文测试", decodeText(cnLe))
        assertEquals("中文测试中文测试", decodeText(cnBe))
        // 不误判：UTF-8 纯 ASCII/中文、GBK 中文（两端序码位均不全命中可打印 ASCII/CJK 常用区）
        assertFalse(looksLikeUtf16WithoutBom("abcdabcd".toByteArray(Charsets.UTF_8)))
        assertFalse(looksLikeUtf16WithoutBom("中文测试中文测试".toByteArray(Charsets.UTF_8)))
        assertFalse(looksLikeUtf16WithoutBom("中文测试中文测试".toByteArray(charset("GBK"))))
        assertEquals("中文测试中文测试", decodeText("中文测试中文测试".toByteArray(Charsets.UTF_8)))
        assertEquals("中文测试中文测试", decodeText("中文测试中文测试".toByteArray(charset("GBK"))))
        // 过短/空不判
        assertFalse(looksLikeUtf16WithoutBom(ByteArray(0)))
        assertFalse(looksLikeUtf16WithoutBom(byteArrayOf(0x61, 0x00)))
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
