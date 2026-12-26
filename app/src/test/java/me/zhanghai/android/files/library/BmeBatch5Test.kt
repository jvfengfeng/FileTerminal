package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.FullTextSearch
import me.zhanghai.android.files.ui.reader.MangaPageExport
import me.zhanghai.android.files.ui.reader.PdfReaderPrefsLogic
import me.zhanghai.android.files.ui.reader.PdfReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch5Test {

    // ---- 任务1 小说全文搜索纯逻辑 ----
    private val chapters = listOf(
        "第一章" to "他走进 Library，推开门。门后是安静的书房，书房里有灯。",
        "第二章" to "第二天，他又来到 library ，借了一本旧书。旧书里夹着书签。",
        "第三章" to "全篇没有这个词，讲的是天气与远方。"
    )

    @Test fun fullTextSearchCaseInsensitiveAcrossChapters() {
        val r = FullTextSearch.search(chapters.size, "library") { chapters[it] }
        assertEquals(2, r.hits.size)
        assertEquals(listOf(0, 1), r.hits.map { it.chapterIndex })
        assertEquals(listOf("第一章", "第二章"), r.hits.map { it.chapterTitle })
        assertFalse(r.truncated)
        assertTrue(r.hits.all { it.fraction in 0f..1f })
        assertTrue(r.hits[0].snippet.contains("Library"))
    }

    @Test fun fullTextSearchEmptyAndNoMatch() {
        assertTrue(FullTextSearch.search(chapters.size, "  ") { chapters[it] }.hits.isEmpty())
        assertTrue(FullTextSearch.search(0, "library") { chapters[it] }.hits.isEmpty())
        val none = FullTextSearch.search(chapters.size, "不存在的词") { chapters[it] }
        assertTrue(none.hits.isEmpty()); assertFalse(none.truncated)
    }

    @Test fun fullTextSearchCapsAt200AndMarksTruncated() {
        val many = listOf("T" to "x".repeat(600))
        val r = FullTextSearch.search(1, "x") { many[it] }
        assertEquals(FullTextSearch.MAX_RESULTS, r.hits.size)
        assertTrue(r.truncated)
        // 恰好 200 次命中且无余下：不算截断
        val exact = listOf("T" to "y".repeat(200))
        val r2 = FullTextSearch.search(1, "y") { exact[it] }
        assertEquals(200, r2.hits.size)
    }

    @Test fun fullTextSnippetWhitespaceAndEdges() {
        assertEquals("a b c", FullTextSearch.normalizeWhitespace("  a\n\t b   c "))
        val s = FullTextSearch.snippetOf("hello world this is a test", 6, 5)
        assertTrue(s.contains("world"))
        val start = FullTextSearch.snippetOf("keyword rest text here", 0, 7)
        assertFalse(start.startsWith("…"))
    }

    // ---- 任务2 PDF 阅读设置记忆纯逻辑 ----
    @Test fun pdfPrefsNormalizeClamps() {
        val n = PdfReaderPrefsLogic.normalize(PdfReaderSettings(fitPolicy = 99, spacing = 999))
        assertEquals(2, n.fitPolicy); assertEquals(PdfReaderPrefsLogic.MAX_SPACING, n.spacing)
        val n2 = PdfReaderPrefsLogic.normalize(PdfReaderSettings(fitPolicy = -3, spacing = -1))
        assertEquals(0, n2.fitPolicy); assertEquals(0, n2.spacing)
        val ok = PdfReaderSettings(night = true, fitPolicy = 1, fitEachPage = false, swipeHorizontal = true, pageSnap = true, spacing = 16)
        assertEquals(ok, PdfReaderPrefsLogic.normalize(ok))
    }

    @Test fun pdfPrefsRestoreDefaultsAndKeysCompatible() {
        assertEquals(PdfReaderSettings(), PdfReaderPrefsLogic.restore(null))
        assertEquals("night", PdfReaderPrefsLogic.KEY_NIGHT) // 夜间键沿用旧值，向后兼容
        assertEquals(0, PdfReaderPrefsLogic.restore(PdfReaderSettings(fitPolicy = 0)).fitPolicy)
    }

    // ---- 任务3 本地漫画单页导出纯逻辑 ----
    @Test fun mangaExportOnlyLocalAllowed() {
        assertTrue(MangaPageExport.canExport("f:/sdcard/comic.zip"))
        assertFalse(MangaPageExport.canExport("v:node-123"))
    }

    @Test fun mangaExportSniffAndNames() {
        assertEquals("image/png", MangaPageExport.sniffMime(byteArrayOf(0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(), 0, 0, 0, 0)))
        assertEquals("image/jpeg", MangaPageExport.sniffMime(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0)))
        assertEquals("image/gif", MangaPageExport.sniffMime("GIF89a".toByteArray(Charsets.US_ASCII)))
        assertEquals("image/jpeg", MangaPageExport.sniffMime(byteArrayOf(1, 2, 3)))
        assertEquals("png", MangaPageExport.extensionForMime("image/png"))
        assertEquals("jpg", MangaPageExport.extensionForMime("unknown"))
        assertEquals("我的漫画_p3.jpg", MangaPageExport.displayName("我的漫画", 2, "jpg"))
        assertEquals("漫画_p1.png", MangaPageExport.displayName("", 0, "png"))
        assertFalse(MangaPageExport.sanitizeBase("a/b:c").contains("/"))
        assertFalse(MangaPageExport.sanitizeBase("a/b:c").contains(":"))
    }
}
