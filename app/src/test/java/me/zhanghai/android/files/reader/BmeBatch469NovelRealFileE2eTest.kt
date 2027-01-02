package me.zhanghai.android.files.reader

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 第469批：小说阅读器 EPUB/TXT 真实文件打开路径端到端单测（Robolectric JVM）。
 *  临时目录生成真实 EPUB/TXT 文件，全程走生产入口 BookLoader.loadKey(本地 f: 路径)：
 *  EPUB container→OPF→spine→NCX 解析、TXT 编码识别与分章、损坏/空文件错误类别透出。
 *  保险箱 v: 路径的密文解密属 VaultManager 仪器化层（见第467/468批口径），本地路径已覆盖
 *  同一 EpubBook/TxtBook 解析层；章节正文逐项对账，不以 UI 层渲染为断言对象。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch469NovelRealFileE2eTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun writeFile(dir: File, name: String, bytes: ByteArray): File {
        val f = File(dir, name)
        f.outputStream().use { it.write(bytes) }
        return f
    }

    private fun load(file: File): Book = BookLoader.loadKey(context, "f:" + file.absolutePath, file.name)

    private fun epubBytes(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(name: String, body: String) {
                z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            put("META-INF/container.xml", "<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\"><rootfiles><rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>")
            put("OEBPS/content.opf", "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"3.0\"><manifest>" +
                "<item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>" +
                "<item id=\"ch1\" href=\"Text/Chapter1.XHTML\" media-type=\"application/xhtml+xml\"/>" +
                "<item id=\"ch2\" href=\"Text/ch2.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "<item id=\"ch3\" href=\"Text/deep/ch3.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "<item id=\"cover\" href=\"cover.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "</manifest><spine toc=\"ncx\">" +
                "<itemref idref=\"ch1\"/><itemref idref=\"ch2\"/><itemref idref=\"ch3\"/><itemref idref=\"cover\" linear=\"no\"/>" +
                "</spine></package>")
            put("OEBPS/toc.ncx", "<ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\"><navMap>" +
                "<navPoint id=\"n1\" playOrder=\"1\"><navLabel><text>第一章 起点</text></navLabel><content src=\"Text/Chapter1.XHTML\"/></navPoint>" +
                "<navPoint id=\"n2\" playOrder=\"2\"><navLabel><text>第二章 风波</text></navLabel><content src=\"Text/ch2.xhtml\"/></navPoint>" +
                "<navPoint id=\"n3\" playOrder=\"3\"><navLabel><text>第三章 归途</text></navLabel><content src=\"Text/deep/ch3.xhtml\"/></navPoint>" +
                "</navMap></ncx>")
            put("OEBPS/Text/Chapter1.XHTML", "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><title>第一章 起点</title></head><body><h1>第一章 起点</h1><p>主角抵达小镇，标记ALPHA469。</p><p>第二段正文BETA469。</p></body></html>")
            put("OEBPS/Text/ch2.xhtml", "<html><body><h2>第二章 风波</h2><p>风波正文标记GAMMA469。</p></body></html>")
            put("OEBPS/Text/deep/ch3.xhtml", "<html><body><p>归途正文标记DELTA469，无标题行。</p></body></html>")
            put("OEBPS/cover.xhtml", "<html><body><p>封面正文MARKCOVER469不应出现。</p></body></html>")
        }
        return out.toByteArray()
    }

    @Test fun realEpubChaptersTitlesAndBodyReconciled() {
        val dir = File.createTempFile("b469epub", "d").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val f = writeFile(dir, "真实小说469.epub", epubBytes())
            val book = load(f)
            assertEquals("实际title:" + book.title, "真实小说469", book.title)
            assertEquals("实际chapterCount:" + book.chapterCount, 3, book.chapterCount)
            assertEquals("第一章 起点", book.chapterTitle(0))
            assertEquals("第二章 风波", book.chapterTitle(1))
            assertEquals("第三章 归途", book.chapterTitle(2))
            assertTrue("ch1正文标记:" + book.chapterText(0), book.chapterText(0).contains("ALPHA469"))
            assertTrue("ch1二段标记:" + book.chapterText(0), book.chapterText(0).contains("BETA469"))
            assertTrue("ch2正文标记:" + book.chapterText(1), book.chapterText(1).contains("GAMMA469"))
            assertTrue("ch3正文标记:" + book.chapterText(2), book.chapterText(2).contains("DELTA469"))
            var all = ""
            for (i in 0 until book.chapterCount) all += book.chapterText(i)
            assertFalse("linear=no封面不得入正文:" + all, all.contains("MARKCOVER469"))
            // 越界索引走既有钳制口径，不崩溃
            assertEquals(book.chapterTitle(2), book.chapterTitle(99))
        } finally { dir.deleteRecursively() }
    }

    @Test fun realTxtUtf8AndGbkChaptersNoGarbled() {
        val dir = File.createTempFile("b469txt", "d").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            val utf8Text = "第一章 启程\n启程正文标记UTF8TAG469。\n第二章 抵达\n抵达正文标记UTF8B469。\n"
            val f1 = writeFile(dir, "UTF8小说469.txt", utf8Text.toByteArray(Charsets.UTF_8))
            val b1 = load(f1)
            assertEquals("实际=b1Count:" + b1.chapterCount, 2, b1.chapterCount)
            assertEquals("第一章 启程", b1.chapterTitle(0))
            assertEquals("第二章 抵达", b1.chapterTitle(1))
            assertTrue("utf8正文:" + b1.chapterText(0), b1.chapterText(0).contains("UTF8TAG469"))
            assertTrue("utf8正文2:" + b1.chapterText(1), b1.chapterText(1).contains("UTF8B469"))
            val gbkText = "第一章 启程\n启程正文标记GBKTAG469中文不乱码。\n第二章 抵达\n抵达正文标记GBKB469。\n"
            val f2 = writeFile(dir, "GBK小说469.txt", gbkText.toByteArray(charset("GBK")))
            val b2 = load(f2)
            assertEquals("实际=b2Count:" + b2.chapterCount, 2, b2.chapterCount)
            assertEquals("第一章 启程", b2.chapterTitle(0))
            assertEquals("第二章 抵达", b2.chapterTitle(1))
            assertTrue("gbk正文不乱码:" + b2.chapterText(0), b2.chapterText(0).contains("GBKTAG469") && b2.chapterText(0).contains("中文不乱码"))
            assertTrue("gbk正文2:" + b2.chapterText(1), b2.chapterText(1).contains("GBKB469"))
            assertFalse("gbk不得含替换符:" + b2.chapterText(0), b2.chapterText(0).contains('\uFFFD'))
        } finally { dir.deleteRecursively() }
    }

    @Test fun corruptAndEmptyEpubSurfaceCategoryNotSilent() {
        val dir = File.createTempFile("b469bad", "d").let { if (it.isDirectory) it else { it.delete(); it.mkdirs(); it } }
        try {
            // 截断 PK 头伪 EPUB：ZipInputStream 首条目为 null，不抛；EpubBook 回无法解析占位章透类别
            val bad = writeFile(dir, "截断小说469.epub", byteArrayOf(80, 75, 3, 4, 1, 2, 3))
            val bk = load(bad)
            assertEquals("实际=badCount:" + bk.chapterCount, 1, bk.chapterCount)
            val badText = bk.chapterText(0)
            assertTrue("截断EPUB应透无法解析类别:" + badText, badText.contains("无法解析") && badText.contains("EPUB"))
            // 空文件 EPUB：同口径占位，不静默空白、不抛裸 ZipException
            val empty = writeFile(dir, "空小说469.epub", ByteArray(0))
            val bk2 = load(empty)
            assertEquals("实际=emptyCount:" + bk2.chapterCount, 1, bk2.chapterCount)
            assertTrue("空EPUB应透无法解析类别:" + bk2.chapterText(0), bk2.chapterText(0).contains("无法解析"))
            // 无可用章节的 EPUB：OPF 在但 spine 文档全缺 → 第499批缺失占位单章（正文标缺失）
            val out = java.io.ByteArrayOutputStream()
            ZipOutputStream(out).use { z ->
                fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
                put("META-INF/container.xml", "<container><rootfile full-path=\"OEBPS/content.opf\"/></container>")
                put("OEBPS/content.opf", "<package><manifest><item id=\"x\" href=\"missing.xhtml\" media-type=\"application/xhtml+xml\"/></manifest><spine><itemref idref=\"x\"/></spine></package>")
            }
            val noCh = writeFile(dir, "无章小说469.epub", out.toByteArray())
            val bk3 = load(noCh)
            assertEquals("实际=noChCount:" + bk3.chapterCount, 1, bk3.chapterCount)
            // 第499批：单 spine 全缺时留缺失占位章（序号对位），正文透缺失类别而非回退拼接空串
            assertTrue("无章EPUB应透缺失类别:" + bk3.chapterText(0), bk3.chapterText(0).contains("缺失"))
            // 空 TXT：TxtBook 单占位章正文，不崩溃
            val emptyTxt = writeFile(dir, "空文本469.txt", ByteArray(0))
            val bk4 = load(emptyTxt)
            assertEquals("实际=emptyTxtCount:" + bk4.chapterCount, 1, bk4.chapterCount)
            assertEquals("", bk4.chapterText(0))
        } finally { dir.deleteRecursively() }
    }
}
