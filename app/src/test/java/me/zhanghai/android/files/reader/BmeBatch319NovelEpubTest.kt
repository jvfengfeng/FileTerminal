package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BmeBatch319NovelEpubTest {

    @Test fun ncxNestedNavPointsKeepOwnTitles() {
        val ncx = "<ncx><navMap>" +
            "<navPoint id=\"n1\"><navLabel><text>Outer</text></navLabel><content src=\"o.xhtml\"/>" +
            "<navPoint id=\"n2\"><navLabel><text>Inner</text></navLabel><content src='i.xhtml#frag'/></navPoint></navPoint>" +
            "<navPoint id=\"n3\"><navLabel><text>Third &amp; More</text></navLabel><content src=\"t.xhtml\"/></navPoint>" +
            "</navMap></ncx>"
        val titles = EpubTitleRules.parseNcxTitles(ncx, "")
        assertEquals(mapOf("o.xhtml" to "Outer", "i.xhtml" to "Inner", "t.xhtml" to "Third & More"), titles)
    }

    @Test fun ncxDirResolution() {
        val ncx = "<navPoint><navLabel><text>Deep</text></navLabel><content src=\"chap.xhtml\"/></navPoint>"
        assertEquals(mapOf("sub/chap.xhtml" to "Deep"), EpubTitleRules.parseNcxTitles(ncx, "sub"))
    }

    @Test fun epubLinearNoExcludedFromChapters() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("META-INF/container.xml", "<container><rootfile full-path=\"OEBPS/content.opf\"/></container>")
            put("OEBPS/content.opf", "<package><manifest>" +
                "<item id=\"c1\" href=\"c1.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "<item id=\"cov\" href=\"cover.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "</manifest><spine><itemref idref=\"c1\"/><itemref idref=\"cov\" linear=\"no\"/></spine></package>")
            put("OEBPS/c1.xhtml", "<html><body><h1>Chapter One</h1><p>Body one text here.</p></body></html>")
            put("OEBPS/cover.xhtml", "<html><body><p>Cover text should not appear</p></body></html>")
        }
        val book = EpubBook("t", baos.toByteArray())
        assertEquals(1, book.chapterCount)
        assertEquals("Chapter One", book.chapterTitle(0))
        assertTrue(book.chapterText(0).contains("Body one"))
    }

    @Test fun epubInvalidNumericEntityDoesNotCrash() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("META-INF/container.xml", "<container><rootfile full-path=\"content.opf\"/></container>")
            put("content.opf", "<package><manifest><item id=\"c1\" href=\"c1.xhtml\" media-type=\"text/html\"/></manifest><spine><itemref idref=\"c1\"/></spine></package>")
            put("c1.xhtml", "<html><body><p>Bad &#x110000; and &#999999999; and &#xD800; entities survive.</p></body></html>")
        }
        val book = EpubBook("t", baos.toByteArray())
        assertEquals(1, book.chapterCount)
        assertTrue(book.chapterText(0).contains("entities survive"))
    }

    @Test fun oddLengthUtf16AndGbkRegression() {
        // odd-length bytes: not judged UTF-16 without BOM, falls through to strict UTF-8 failure then GBK
        assertEquals(false, looksLikeUtf16WithoutBom(byteArrayOf(0x61, 0x00, 0x62)))
        assertEquals("\u4e2d\u6587\u6d4b\u8bd5\u4e2d\u6587\u6d4b\u8bd5", decodeText("\u4e2d\u6587\u6d4b\u8bd5\u4e2d\u6587\u6d4b\u8bd5".toByteArray(charset("GBK"))))
    }
}
