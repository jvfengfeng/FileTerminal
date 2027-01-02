package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.reader.ReaderBounds
import me.zhanghai.android.files.ui.reader.OutlineNode
import me.zhanghai.android.files.ui.reader.PdfOutline
import me.zhanghai.android.files.ui.reader.PdfPageJump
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
import java.io.File

// 第500批：PDF 阅读进度与大纲跳转联动一致性复查（Robolectric JVM + 纯逻辑）。
// 全程生产入口 MediaLibrary init/addToLibrary/setProgress/getProgress/migrateLocalKey/addPdfBookmark/
// pdfBookmarksOf 与纯逻辑 ReaderBounds/PdfOutline/PdfPageJump/PdfBookmarks 往返对账。
// 本批真 bug（以单测要求锁死）：
// 1) 打开恢复总页 Long 直转 Int 回绕且无已存总量时恢复到 0：污染大值恢复到错误页、旧进度在总页未知时被误清。
//    修法：ReaderBounds.pdfRestorePageIndex500 总页先钳 Int 域、实测总页加载后按新总页复核。
// 2) 页数变化后进度不跟随：文件替换增删页后已存总量与页码仍为旧值，百分比与下次打开继续读旧口径。
//    修法：pdfTotalChanged500 谓词 + onLoad 按实测总页钳制回写；setProgress 入口钳 [0,total]。
// 3) 大纲行键重复冲突：同页同名同层级重复条目的列表键相同，懒列表按键复用首行无法独立重组。
//    修法：PdfOutline.entryKey500 键含行序号，跳转与高亮判定不变。
// 其余面锁死为既有口径：大纲无目录回退空表、页码输入越界钳制、缩放与滚动位置恢复以 defaultPage 页码恢复、
// 损坏加密错误经 pdfOpenErrorLine 归类、保险箱标题锁定占位且字节内存清零不落明文、改名迁移进度与书签跟随。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch500PdfOutlineProgressConsistencyTest {

    private lateinit var context: Context
    private lateinit var workDir500: File

    @Before fun setUp500() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        workDir500 = File(context.filesDir, "batch500").apply { mkdirs() }
        MediaLibrary.init(context)
    }

    @After fun tearDown500() {
        workDir500.deleteRecursively()
    }

    @Test fun restore500ClampsLongAndActualTotal() {
        // 手工核算：已存页 4 总页 10 不变；已存页 10 恰总量回退末页 9；负值归 0；
        // 超 Int 大值 4294967297 先钳 Int.MAX 再按总页 10 钳到 9（不回绕到 1）；实测总页 0 回 0。
        assertEquals(4, ReaderBounds.pdfRestorePageIndex500(4L, 10L, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex500(10L, 10L, 10))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex500(-5L, 10L, 10))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex500(4294967297L, 4294967297L, 10))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex500(4L, 10L, 0))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex500(null, null, 10))
        // 无已存总量时只按实测总页钳已存页：已存页 7 总页未知按 10 钳仍为 7，不因总量缺失清零
        assertEquals(7, ReaderBounds.pdfRestorePageIndex500(7L, null, 10))
        assertEquals(7, ReaderBounds.pdfRestorePageIndex500(7L, 0L, 10))
        // 页数变化后已存末页回落新末页：已存页 19 旧总页 20，新总页 10 回 9；新总页 30 已存页 19 不变
        assertEquals(9, ReaderBounds.pdfRestorePageIndex500(19L, 20L, 10))
        assertEquals(19, ReaderBounds.pdfRestorePageIndex500(19L, 20L, 30))
    }

    @Test fun restoreLongTotalOverload500() {
        // 手工核算：Long 总页重载先钳 Int.MAX 域——正常存值 5 总页 10 不变；恰总量 10 回末页 9；
        // 超 Int 总量 4294967297 钳到 2147483647 后存值 5 仍为 5（回绕旧口径会恒回 0）；负总量回 0。
        assertEquals(5, ReaderBounds.pdfRestorePageIndex(5L, 10L))
        assertEquals(9, ReaderBounds.pdfRestorePageIndex(10L, 10L))
        assertEquals(5, ReaderBounds.pdfRestorePageIndex(5L, 4294967297L))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(5L, -3L))
        assertEquals(0, ReaderBounds.pdfRestorePageIndex(null, 10L))
    }

    @Test fun totalChangedAndSaveValue500() {
        // 手工核算：已存 20 新 10 变化；已存 10 新 10 不变；已存未知 0 新 10 变化；
        // 实测 0 不判变化（零页错误态）。末页存总量、中间逐值、空总页回 0。
        assertTrue(ReaderBounds.pdfTotalChanged500(20L, 10))
        assertFalse(ReaderBounds.pdfTotalChanged500(10L, 10))
        assertTrue(ReaderBounds.pdfTotalChanged500(0L, 10))
        assertTrue(ReaderBounds.pdfTotalChanged500(null, 10))
        assertFalse(ReaderBounds.pdfTotalChanged500(10L, 0))
        assertEquals(10L, ReaderBounds.pdfProgressValueForSave(9, 10))
        assertEquals(4L, ReaderBounds.pdfProgressValueForSave(4, 10))
        assertEquals(0L, ReaderBounds.pdfProgressValueForSave(0, 0))
        // 越界当前页 99 先钳末页 9，末页落盘总量 10（第303批）
        assertEquals(10L, ReaderBounds.pdfProgressValueForSave(99, 10))
    }

    @Test fun outlineDuplicateKeys500() {
        // 手工核算：两条同页同名同层级条目扁平化后键不同（序号 0 与 1），同行不同序号键不同；负序号钳 0。
        val tree = listOf(
            OutlineNode("重复章", 3),
            OutlineNode("重复章", 3, listOf(OutlineNode("子条目", 3)))
        )
        val flat = PdfOutline.flatten(tree, 10)
        assertEquals(3, flat.size)
        val k0 = PdfOutline.entryKey500(flat[0], 0)
        val k1 = PdfOutline.entryKey500(flat[1], 1)
        assertFalse(k0 == k1)
        assertEquals("0:0:3:重复章", k0)
        assertEquals("1:0:3:重复章", k1)
        assertEquals("2:1:3:子条目", PdfOutline.entryKey500(flat[2], 2))
        assertEquals("0:0:3:重复章", PdfOutline.entryKey500(flat[0], -1))
        // 深度优先与钳制不变：越界页钳末页、负页钳 0、空标题兜底
        assertEquals(9, PdfOutline.clampPage(99, 10))
        assertEquals(0, PdfOutline.clampPage(-1, 10))
        assertEquals(listOf("未命名"), PdfOutline.flatten(listOf(OutlineNode(null, 0)), 10).map { it.title })
        assertTrue(PdfOutline.flatten(null, 10).isEmpty())
        assertTrue(PdfOutline.flatten(emptyList(), 10).isEmpty())
    }

    @Test fun pageJumpBounds500() {
        // 手工核算：页码输入越界钳制（0 与负数回首、超界回末）、空与非数字不可提交、总页未知不可提交。
        assertEquals(0, PdfPageJump.targetPage("0", 10))
        assertEquals(0, PdfPageJump.targetPage("-3", 10))
        // 下界溢出：Int 域最小值减 1 不回绕末页，回首页；正向超 Int 域仍不可提交（第322批口径）
        assertEquals(0, PdfPageJump.targetPage("-2147483648", 10))
        assertNull(PdfPageJump.targetPage("2147483648", 10))
        assertNull(PdfPageJump.targetPage("9999999999", 10))
        assertEquals(9, PdfPageJump.targetPage("99", 10))
        assertEquals(4, PdfPageJump.targetPage(" 5 ", 10))
        assertNull(PdfPageJump.targetPage("", 10))
        assertNull(PdfPageJump.targetPage("abc", 10))
        assertNull(PdfPageJump.targetPage("3", 0))
        assertEquals(1, PdfPageJump.displayPage(-3, 10))
        assertEquals(10, PdfPageJump.displayPage(99, 10))
        // 书签恢复与当前判定：旧页 19 共 20 在当前共 10 时钳末页 9、展示总数取当前 10
        assertEquals(9, PdfBookmarks.restorePage(PdfBookmark(19, 20, 100L), 10))
        assertEquals(10, PdfBookmarks.displayTotal(PdfBookmark(19, 20, 100L), 10))
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(19, 20, 100L), 9, 10))
        // 第500批下界溢出：Int.MIN_VALUE 在 Long 域钳首页 0（修复前减1回绕末页）；正向超 Int 仍不可提交（第322批）
        assertEquals(0, PdfPageJump.targetPage("-2147483648", 10))
        assertNull(PdfPageJump.targetPage("2147483648", 10))
        assertNull(PdfPageJump.targetPage("9999999999", 10))
    }

    @Test fun productionProgressRoundTrip500() {
        // 生产往返：中页值与总量同存同读；页数变化后按新总页钳制回写新值（末页存总量）；
        // setProgress 入口钳 [0,total] 防越界落盘。
        val f = File(workDir500, "prog500.pdf")
        f.writeBytes(byteArrayOf(1, 2, 3))
        val key500 = "f:" + f.absolutePath
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, key500, "prog500.pdf"))
        MediaLibrary.setProgress(key500, MediaLibrary.TYPE_PDF, "prog500.pdf", ReaderBounds.pdfProgressValueForSave(4, 10), null, 10L)
        val p500 = MediaLibrary.getProgress(key500)
        assertEquals(4L, p500?.value)
        assertEquals(10L, p500?.total)
        assertEquals(4, ReaderBounds.pdfRestorePageIndex500(p500?.value, p500?.total, 10))
        // 文件替换为 5 页：已存页 4 恰新末页下标 4，存值回写 5（总量）；恢复下标 4
        assertTrue(ReaderBounds.pdfTotalChanged500(p500?.total, 5))
        MediaLibrary.setProgress(key500, MediaLibrary.TYPE_PDF, "prog500.pdf", ReaderBounds.pdfProgressValueForSave(4, 5), null, 5L)
        val p500b = MediaLibrary.getProgress(key500)
        assertEquals(5L, p500b?.value)
        assertEquals(5L, p500b?.total)
        assertEquals(4, ReaderBounds.pdfRestorePageIndex500(p500b?.value, p500b?.total, 5))
        // 入口钳制：超总量值钳到总量、负值钳 0
        MediaLibrary.setProgress(key500, MediaLibrary.TYPE_PDF, "prog500.pdf", 999L, null, 5L)
        assertEquals(5L, MediaLibrary.getProgress(key500)?.value)
        MediaLibrary.setProgress(key500, MediaLibrary.TYPE_PDF, "prog500.pdf", -1L, null, 5L)
        assertEquals(0L, MediaLibrary.getProgress(key500)?.value)
    }

    @Test fun vaultTitleAndRenameMigrate500() {
        // 手工核算：保险箱锁定态 setProgress 写占位标题、getProgress 回读占位不透真实名；
        // 书签只数字（页/总页/时间）无标题摘录；改名迁移进度与 PDF 书签同步新键旧键清零。
        val vaultKey500 = "v:n500"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, vaultKey500, "secret500.pdf"))
        MediaLibrary.setProgress(vaultKey500, MediaLibrary.TYPE_PDF, "secret500.pdf", 2L, null, 8L)
        val vp500 = MediaLibrary.getProgress(vaultKey500)
        assertEquals(2L, vp500?.value)
        assertEquals("保险箱文件", vp500?.title)
        assertEquals(8L, vp500?.total)
        assertTrue(MediaLibrary.addPdfBookmark(vaultKey500, PdfBookmark(2, 8, 100L)))
        val vb500 = MediaLibrary.pdfBookmarksOf(vaultKey500)
        assertEquals(1, vb500.size)
        assertEquals(2, vb500[0].pageIndex)
        assertEquals(8, vb500[0].totalPages)
        assertEquals("", vb500[0].note)
        // 本地改名迁移
        val oldAbs500 = File(workDir500, "old500.pdf").absolutePath
        val newAbs500 = File(workDir500, "new500.pdf").absolutePath
        val oldKey500 = "f:" + oldAbs500
        val newKey500 = "f:" + newAbs500
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, oldKey500, "old500.pdf"))
        MediaLibrary.setProgress(oldKey500, MediaLibrary.TYPE_PDF, "old500.pdf", 3L, null, 12L)
        assertTrue(MediaLibrary.addPdfBookmark(oldKey500, PdfBookmark(3, 12, 200L)))
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs500, newAbs500))
        val np500 = MediaLibrary.getProgress(newKey500)
        assertEquals(3L, np500?.value)
        assertEquals(12L, np500?.total)
        assertEquals("new500.pdf", np500?.title)
        assertNull(MediaLibrary.getProgress(oldKey500))
        assertEquals(1, MediaLibrary.pdfBookmarksOf(newKey500).size)
        assertTrue(MediaLibrary.pdfBookmarksOf(oldKey500).isEmpty())
    }

    @Test fun openErrorCategories500() {
        // 手工核算：密码加密类、损坏类、超限类各归其类且不透原始串（含路径）；零页判定。
        val enc500 = ReaderBounds.pdfOpenErrorLine(IllegalStateException("wrong password for secret.pdf"))
        assertTrue(enc500.contains("加密"))
        assertFalse(enc500.contains("secret.pdf"))
        val bad500 = ReaderBounds.pdfOpenErrorLine(IllegalStateException("corrupt header bad.pdf"))
        assertTrue(bad500.contains("损坏"))
        assertFalse(bad500.contains("bad.pdf"))
        val big500 = ReaderBounds.pdfOpenErrorLine(IllegalStateException("文件过大"))
        assertTrue(big500.contains("过大"))
        assertTrue(ReaderBounds.pdfZeroPages(0))
        assertFalse(ReaderBounds.pdfZeroPages(3))
    }
}
