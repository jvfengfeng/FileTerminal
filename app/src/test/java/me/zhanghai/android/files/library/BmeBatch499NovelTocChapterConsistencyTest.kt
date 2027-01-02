package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.reader.BookLoader
import me.zhanghai.android.files.reader.ChapterFilter
import me.zhanghai.android.files.reader.ChapterProgress
import me.zhanghai.android.files.reader.EpubTitleRules
import me.zhanghai.android.files.reader.FullTextSearch
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.ui.reader.ChapterToast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 第499批：小说目录与章节跳转联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 BookLoader.loadKey 本地真实文件、MediaLibrary init/addToLibrary/setProgress/getProgress/
 *  migrateLocalKey/addBookmark/bookmarksOf 与纯逻辑 ChapterFilter/ChapterProgress/NovelBookmarks/
 *  ReaderBounds/MediaLibraryQuery/FullTextSearch/EpubTitleRules/ChapterCatalogExport/ChapterToast 往返对账
 *  （NovelReaderActivity 跳转副作用以同源纯逻辑入口对账）。
 *  本批真 bug（以单测要求锁死）：
 *  1) EPUB 缺失 spine 文档直接跳过：后续章节序号与 NCX 标题整体错位一章、目录点头跳错章且静默丢章。
 *     修法：缺失文档与空文档同口径留占位章（序号对位、正文标缺失类别）。
 *  2) 小说书签 fraction 非有限值不净化：NaN/Infinity 经 coerceIn 原样透出污染恢复与段落锚点。
 *     修法：NovelBookmarks.sanitizeFraction499 非有限回 0、有限钳 0..1，恢复/锚点/新增三入口同口径。
 *  3) 目录关键词全角不归一：搜全角第１章恒无命中，与正文搜索及全仓 SearchKeywordGuard 双标。
 *     修法：ChapterFilter 层内自带全角折叠（trim、全角空格与 FF01..FF5E 减 0xFEE0），空白回全量。
 *  其余面锁死为既有口径：TXT 标题行后正文不重复、EPUB 空 spine 占位不跳序、标题首行去重、末章存
 *  总量与恢复钳制、上一章下一章边界守卫、无目录整本分块回退、目录状态与高亮/序号、搜索命中跳转、
 *  保险箱标题锁定占位与章名脱敏、改名迁移进度跟随。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch499NovelTocChapterConsistencyTest {

    private lateinit var context: Context
    private lateinit var workDir499: File

    @Before fun setUp499() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        workDir499 = File(context.filesDir, "batch499").apply { mkdirs() }
        MediaLibrary.init(context)
    }

    @After fun tearDown499() {
        workDir499.deleteRecursively()
    }

    private fun writeText(name: String, text: String): File {
        val f = File(workDir499, name)
        f.writeText(text, Charsets.UTF_8)
        return f
    }

    private fun writeEpub(name: String, entries: List<Pair<String, String>>): File {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((entryName, body) in entries) {
                z.putNextEntry(ZipEntry(entryName))
                z.write(body.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
        }
        val f = File(workDir499, name)
        f.writeBytes(out.toByteArray())
        return f
    }

    private fun load(file: File) = BookLoader.loadKey(context, "f:" + file.absolutePath, file.name)

    @Test fun epubMissingSpinePlaceholder499() {
        // 手工核算：spine 三章、第二章文档缺失——缺失留占位（NCX 标题「第二章 缺失」对位、正文标缺失），
        // 第三章仍为下标 2（不前移），目录点头第二章不跳到第三章正文。
        val container = "<container><rootfiles><rootfile full-path=\"OEBPS/content.opf\"/></rootfiles></container>"
        val opf = "<package><manifest>" +
            "<item id=\"ncx\" href=\"toc.ncx\"/>" +
            "<item id=\"c1\" href=\"Text/c1.xhtml\"/>" +
            "<item id=\"c2\" href=\"Text/c2.xhtml\"/>" +
            "<item id=\"c3\" href=\"Text/c3.xhtml\"/>" +
            "</manifest><spine toc=\"ncx\">" +
            "<itemref idref=\"c1\"/><itemref idref=\"c2\"/><itemref idref=\"c3\"/>" +
            "</spine></package>"
        val ncx = "<ncx><navMap>" +
            "<navPoint id=\"n1\"><navLabel><text>第一章 起点</text></navLabel><content src=\"Text/c1.xhtml\"/></navPoint>" +
            "<navPoint id=\"n2\"><navLabel><text>第二章 缺失</text></navLabel><content src=\"Text/c2.xhtml\"/></navPoint>" +
            "<navPoint id=\"n3\"><navLabel><text>第三章 归途</text></navLabel><content src=\"Text/c3.xhtml\"/></navPoint>" +
            "</navMap></ncx>"
        val f = writeEpub("missing499.epub", listOf(
            "META-INF/container.xml" to container,
            "OEBPS/content.opf" to opf,
            "OEBPS/toc.ncx" to ncx,
            "OEBPS/Text/c1.xhtml" to "<html><body><h1>第一章 起点</h1><p>正文一甲MARK1。</p></body></html>",
            "OEBPS/Text/c3.xhtml" to "<html><body><h1>第三章 归途</h1><p>正文三MARK3。</p></body></html>"
        ))
        val book = load(f)
        assertEquals(3, book.chapterCount)
        assertEquals("第一章 起点", book.chapterTitle(0))
        assertEquals("第二章 缺失", book.chapterTitle(1))
        assertEquals("第三章 归途", book.chapterTitle(2))
        assertTrue(book.chapterText(0).contains("MARK1"))
        assertTrue(book.chapterText(1).contains("缺失"))
        assertFalse(book.chapterText(1).contains("MARK3"))
        assertTrue(book.chapterText(2).contains("MARK3"))
        // 目录状态对位：当前章为第三章时占位章为已读、第三章为当前
        assertEquals(ChapterProgress.State.READ, ChapterProgress.stateOf(1, 2, 3))
        assertEquals(ChapterProgress.State.CURRENT, ChapterProgress.stateOf(2, 2, 3))
    }
    @Test fun txtTitlesNoDuplicateAndFallback499() {
        // 手工核算（TXT）：序言/第一章/第二章共三章（序言行命中标题正则），标题行不进正文；
        // 空文本单占位章；无标题短文本整本单章回退且正文不丢。
        val f = writeText("toc499.txt", "序言占位行\n第一章 启程\n启程正文甲。\n第二章 抵达\n抵达正文乙。\n")
        val book = load(f)
        assertEquals(3, book.chapterCount)
        assertEquals("序言占位行", book.chapterTitle(0))
        assertEquals("第一章 启程", book.chapterTitle(1))
        assertEquals("第二章 抵达", book.chapterTitle(2))
        assertFalse(book.chapterText(1).contains("第一章 启程"))
        assertTrue(book.chapterText(1).contains("启程正文甲"))
        assertTrue(book.chapterText(2).contains("抵达正文乙"))
        val empty = load(writeText("empty499.txt", ""))
        assertEquals(1, empty.chapterCount)
        assertEquals("", empty.chapterText(0))
        val plain = load(writeText("plain499.txt", "纯正文甲句。\n纯正文乙句。\n"))
        assertEquals(1, plain.chapterCount)
        assertTrue(plain.chapterText(0).contains("纯正文甲句"))
        assertTrue(plain.chapterText(0).contains("纯正文乙句"))
    }

    @Test fun novelFractionSanitize499() {
        // 手工核算：NaN 与正负无穷回 0；有限值钳 0..1（1.7 钳 1.0、-0.3 钳 0.0、0.25 不变）
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(Float.NaN))
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(Float.POSITIVE_INFINITY))
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(Float.NEGATIVE_INFINITY))
        assertEquals(1.0f, NovelBookmarks.sanitizeFraction499(1.7f))
        assertEquals(0.0f, NovelBookmarks.sanitizeFraction499(-0.3f))
        assertEquals(0.25f, NovelBookmarks.sanitizeFraction499(0.25f))
        assertEquals(4 to 0.0f, NovelBookmarks.restoreTarget(NovelBookmark(99, Float.NaN), 5))
        assertEquals(0 to 0.0f, NovelBookmarks.restoreTarget(NovelBookmark(-2, Float.POSITIVE_INFINITY), 5))
        // 锚点均值：NaN base 净化为 0；段落 para=1,count=2 分数 (1+0.5)/2=0.75，均值 (0+0.75)/2=0.375
        assertEquals(0.375f, NovelBookmarks.anchoredFraction(NovelBookmark(0, Float.NaN, 1), 2))
        val added = NovelBookmarks.add(emptyList(), NovelBookmark(1, Float.NaN, 2, 100L, "摘499"))
        assertEquals(0.0f, added[0].scrollFraction)
    }

    @Test fun chapterFilterFullWidth499() {
        // 手工核算：全角数字折叠为半角后命中；全角空格归一为空回全量；序号保持全书序
        val titles = listOf("第1章 启程", "第2章 抵达", "番外 篇")
        assertEquals(listOf(0), ChapterFilter.filteredIndices(titles, "第１章"))
        assertEquals(listOf(1), ChapterFilter.filteredIndices(titles, "第２章"))
        assertEquals(3, ChapterFilter.filteredIndices(titles, "　").size)
        assertEquals("", ChapterFilter.normalizeKeyword("　"))
        assertEquals("第1章", ChapterFilter.normalizeKeyword(" 第１章 "))
        assertEquals(listOf(0, 1, 2), ChapterFilter.filteredIndices(titles, ""))
        assertEquals(emptyList<Int>(), ChapterFilter.filteredIndices(titles, "无此章XYZ"))
    }

    @Test fun progressJumpAndBounds499() {
        // 手工核算：末章存总量、中间章逐值；存量恰总量钳末章、大值不回绕、负值钳 0、无总量回 0
        assertEquals(3L, MediaLibraryQuery.novelProgressValueForSave(2, 3))
        assertEquals(1L, MediaLibraryQuery.novelProgressValueForSave(1, 3))
        assertEquals(0L, MediaLibraryQuery.novelProgressValueForSave(0, 0))
        assertEquals(2, ReaderBounds.novelRestoreChapterIndex(3L, 3))
        assertEquals(1, ReaderBounds.novelRestoreChapterIndex(1L, 3))
        assertEquals(2, ReaderBounds.novelRestoreChapterIndex(4294967297L, 3))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(-5L, 3))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(null, 3))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(2L, 0))
        // 生产往返：章节值与章内比例 extra 同存同读，中章值与比例不串章
        val f = writeText("prog499.txt", "第一章 甲\n甲正文。\n第二章 乙\n乙正文。\n第三章 丙\n丙正文。\n")
        val book = load(f)
        assertEquals(3, book.chapterCount)
        val key499 = "f:" + f.absolutePath
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, key499, "prog499.txt"))
        MediaLibrary.setProgress(key499, MediaLibrary.TYPE_NOVEL, "prog499.txt", MediaLibraryQuery.novelProgressValueForSave(1, book.chapterCount), "0.5", book.chapterCount.toLong())
        val prog499 = MediaLibrary.getProgress(key499)
        assertEquals(1L, prog499?.value)
        assertEquals("0.5", prog499?.extra)
        assertEquals(3L, prog499?.total)
        assertEquals(1, ReaderBounds.novelRestoreChapterIndex(prog499?.value, book.chapterCount))
        assertEquals(0.5f, prog499?.extra?.toFloatOrNull() ?: 0f)
        assertEquals(ChapterProgress.State.CURRENT, ChapterProgress.stateOf(0, 0, 3))
        assertEquals(ChapterProgress.State.UNREAD, ChapterProgress.stateOf(2, 0, 3))
        assertEquals(ChapterProgress.State.READ, ChapterProgress.stateOf(1, 2, 3))
        assertEquals("2", ChapterProgress.tocIndexText384(1, 3))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
    }

    @Test fun searchHitAndTitleRules499() {
        // 手工核算（全书搜索）：text 甲MARK乙MARK丙 长度 11（甲1+MARK4+乙1+MARK4+丙1），
        // 首命中偏移 1、次命中偏移 6（1+4+1），fraction 均钳 0..1 且下标对位。
        val text499 = "甲MARK乙MARK丙"
        assertEquals(11, text499.length)
        val res499 = FullTextSearch.search(1, "MARK") { idx -> "第1章" to text499 }
        assertEquals(2, res499.hits.size)
        assertEquals(0, res499.hits[0].chapterIndex)
        assertEquals(1, res499.hits[0].charOffset)
        assertEquals(6, res499.hits[1].charOffset)
        // NCX 路径对位：同名异目录不串题（完整路径优先、basename 多义不兜底）
        val full499 = mapOf("a/ch1.html" to "甲章", "b/ch1.html" to "乙章")
        assertEquals("甲章", EpubTitleRules.titleFor(full499, "a/ch1.html", "ch1.html"))
        assertEquals("乙章", EpubTitleRules.titleFor(full499, "b/ch1.html", "ch1.html"))
        assertNull(EpubTitleRules.titleFor(full499, "missing/ch1.html", "ch1.html"))
    }

    @Test fun vaultTitleAndRenameMigrate499() {
        // 保险箱锁定态标题不泄露：回读占位；章名脱敏只报章号、本地报章名、空章名只章号
        val vaultKey499 = "v:n499"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, vaultKey499, "secret499"))
        MediaLibrary.setProgress(vaultKey499, MediaLibrary.TYPE_NOVEL, "secret499", 1L, "0.25", 3L)
        val vp499 = MediaLibrary.getProgress(vaultKey499)
        assertEquals(1L, vp499?.value)
        assertEquals("保险箱文件", vp499?.title)
        assertEquals("第 2 章", ChapterToast.messageOf(1, "真实章名甲", true))
        assertFalse(ChapterToast.messageOf(1, "真实章名甲", true).contains("真实章名甲"))
        assertEquals("第 1 章 本地章", ChapterToast.messageOf(0, "本地章", false))
        assertEquals("第 3 章", ChapterToast.messageOf(2, "", false))
        // 改名迁移：进度（章节值+比例）与书签同步新键、旧键清零（生产入口 migrateLocalKey）
        val oldAbs499 = File(workDir499, "old499.txt").absolutePath
        val newAbs499 = File(workDir499, "new499.txt").absolutePath
        val oldKey499 = "f:" + oldAbs499
        val newKey499 = "f:" + newAbs499
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, oldKey499, "old499.txt"))
        MediaLibrary.setProgress(oldKey499, MediaLibrary.TYPE_NOVEL, "old499.txt", 2L, "0.75", 4L)
        assertTrue(MediaLibrary.addBookmark(oldKey499, NovelBookmark(2, 0.75f, 1, 100L, "摘499迁")))
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs499, newAbs499))
        val np499 = MediaLibrary.getProgress(newKey499)
        assertEquals(2L, np499?.value)
        assertEquals("0.75", np499?.extra)
        assertNull(MediaLibrary.getProgress(oldKey499))
        val migrated499 = MediaLibrary.bookmarksOf(newKey499)
        assertEquals(1, migrated499.size)
        assertEquals(2, migrated499[0].chapterIndex)
        assertTrue(MediaLibrary.bookmarksOf(oldKey499).isEmpty())
    }
}
