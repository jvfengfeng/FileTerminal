package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BmeBatch278NovelEncodingProgressTest {

    @Test fun chunkEndPrefersNewlineNearTarget() {
        val text = "a".repeat(10) + "\n" + "b".repeat(10) + "\n" + "c".repeat(10)
        // target 10: rough=10 is newline itself, after=10 within hi=15 -> 11
        assertEquals(11, TxtChunkRules.chunkEnd(text, 0, 10))
        // no newline at all -> rough cut
        assertEquals(10, TxtChunkRules.chunkEnd("x".repeat(30), 0, 10))
        // last chunk
        assertEquals(5, TxtChunkRules.chunkEnd("hello", 0, 10))
        // start at end
        assertEquals(5, TxtChunkRules.chunkEnd("hello", 5, 10))
    }

    @Test fun chunkEndHardCapTwoTimesTarget() {
        val text = "a".repeat(30) + "\n" + "tail"
        // rough=10, after=30 > hi=15 and before=-1 < lo=5 -> choose after+1=31 but hard cap 20
        assertEquals(20, TxtChunkRules.chunkEnd(text, 0, 10))
    }

    @Test fun txtBookNoHeadingChunksOnParagraphBoundary() {
        val body = "p1line\n" + "x".repeat(4000) + "\n" + "second"
        val book = TxtBook("t", body.toByteArray(Charsets.UTF_8))
        // first chunk ends after first newline following 4000 chars, not mid-paragraph at 4000
        assertEquals(4008, body.indexOf("second"))
        assertEquals(2, book.chapterCount)
        assertEquals("second", book.chapterText(1))
    }

    @Test fun declaredCharsetNormalization() {
        assertEquals("UTF-8", TxtChunkRules.normalizeDeclaredCharset("utf-8"))
        assertEquals("UTF-8", TxtChunkRules.normalizeDeclaredCharset("UTF8"))
        assertEquals("GBK", TxtChunkRules.normalizeDeclaredCharset("gb2312"))
        assertEquals("GBK", TxtChunkRules.normalizeDeclaredCharset("GB18030"))
        assertEquals("ISO-8859-1", TxtChunkRules.normalizeDeclaredCharset("windows-1252"))
        assertNull(TxtChunkRules.normalizeDeclaredCharset("shift_jis"))
        assertNull(TxtChunkRules.normalizeDeclaredCharset(""))
        assertEquals("GBK", TxtChunkRules.declaredCharsetName("<meta charset=\"GBK\">"))
        assertEquals("UTF-8", TxtChunkRules.declaredCharsetName("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\">"))
        assertNull(TxtChunkRules.declaredCharsetName("<html><body>hi"))
    }

    @Test fun epubDecodeHonorsDeclaredGbk() {
        val html = "<meta charset=\"GBK\">\u4e2d\u6587"
        val bytes = html.toByteArray(charset("GBK"))
        assertEquals(html, TxtChunkRules.decodeEpubContent(bytes))
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "hi".toByteArray(Charsets.UTF_8)
        assertEquals("hi", TxtChunkRules.decodeEpubContent(bom))
        assertEquals("plain", TxtChunkRules.decodeEpubContent("plain".toByteArray(Charsets.UTF_8)))
    }
}
