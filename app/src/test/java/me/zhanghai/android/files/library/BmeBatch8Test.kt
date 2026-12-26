package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.MangaPaging
import me.zhanghai.android.files.ui.reader.PdfPageJump
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch8Test {

    // ---- 任务1 漫画封面单独一页配对纯逻辑 ----
    @Test fun mangaCoverAlonePairing() {
        // 开启: 第0页单独, 其余两两配对
        assertEquals(1, MangaPaging.spreadCount(1, 2, true))
        assertEquals(2, MangaPaging.spreadCount(2, 2, true)) // [0],[1]
        assertEquals(2, MangaPaging.spreadCount(3, 2, true)) // [0],[1,2]
        assertEquals(3, MangaPaging.spreadCount(5, 2, true)) // [0],[1,2],[3,4]
        assertEquals(4, MangaPaging.spreadCount(6, 2, true)) // [0],[1,2],[3,4],[5]
    }

    @Test fun mangaCoverAlonePages() {
        // total=6, perSpread=2, coverAlone=true: spreads = [0],[1,2],[3,4],[5]
        assertEquals(listOf(0), MangaPaging.pagesOfSpread(0, 2, 6, true))
        assertEquals(listOf(1, 2), MangaPaging.pagesOfSpread(1, 2, 6, true))
        assertEquals(listOf(3, 4), MangaPaging.pagesOfSpread(2, 2, 6, true))
        assertEquals(listOf(5), MangaPaging.pagesOfSpread(3, 2, 6, true))
        assertEquals(4, MangaPaging.spreadCount(6, 2, true))
        assertEquals(0, MangaPaging.spreadOfPage(0, 2, true))
        assertEquals(1, MangaPaging.spreadOfPage(1, 2, true))
        assertEquals(1, MangaPaging.spreadOfPage(2, 2, true))
        assertEquals(2, MangaPaging.spreadOfPage(3, 2, true))
        assertEquals(3, MangaPaging.spreadOfPage(5, 2, true))
        assertEquals(1, MangaPaging.firstPageOfSpread(1, 2, 6, true))
        assertEquals(3, MangaPaging.firstPageOfSpread(2, 2, 6, true))
        assertEquals(5, MangaPaging.firstPageOfSpread(3, 2, 6, true))
    }

    @Test fun mangaCoverAloneOffUnchanged() {
        // 关闭时与原逻辑一致: [0,1],[2,3],[4,5]
        assertEquals(3, MangaPaging.spreadCount(6, 2, false))
        assertEquals(listOf(0, 1), MangaPaging.pagesOfSpread(0, 2, 6, false))
        assertEquals(listOf(4, 5), MangaPaging.pagesOfSpread(2, 2, 6, false))
        // 单页模式忽略 coverAlone
        assertEquals(6, MangaPaging.spreadCount(6, 1, true))
        assertEquals(listOf(3), MangaPaging.pagesOfSpread(3, 1, 6, true))
        // 旧三参重载不变
        assertEquals(3, MangaPaging.spreadCount(6, 2))
        assertEquals(2, MangaPaging.firstPageOfSpread(1, 2, 6))
        // 空书
        assertEquals(0, MangaPaging.spreadCount(0, 2, true))
        assertTrue(MangaPaging.pagesOfSpread(0, 2, 0, true).isEmpty())
        // 往返一致: 每页的 spread 首页 <= 页 < 下一 spread 首页
        for (p in 0 until 6) {
            val s = MangaPaging.spreadOfPage(p, 2, true)
            assertTrue(p in MangaPaging.pagesOfSpread(s, 2, 6, true))
        }
    }

    // ---- 任务2 文件大小格式化与排序纯逻辑 ----
    @Test fun mediaSizeFormat() {
        assertEquals("", MediaSize.format(-1L))
        assertEquals("", MediaSize.format(-100L))
        assertEquals("0 B", MediaSize.format(0L))
        assertEquals("512 B", MediaSize.format(512L))
        assertEquals("1.0 KB", MediaSize.format(1024L))
        assertEquals("1.5 KB", MediaSize.format(1536L))
        assertEquals("1.0 MB", MediaSize.format(1024L * 1024L))
        assertEquals("2.5 MB", MediaSize.format(5L * 1024L * 1024L / 2L))
        assertEquals("1.0 GB", MediaSize.format(1024L * 1024L * 1024L))
        assertEquals(MediaSize.UNKNOWN, MediaSize.normalize(-5L))
        assertTrue(MediaSize.isKnown(0L))
        assertTrue(!MediaSize.isKnown(-1L))
    }

    @Test fun mediaSizeSortOrder() {
        fun entry(key: String, size: Long, addedAt: Long) = MediaEntry(
            MediaItem(key = key, type = "novel", title = key, addedAt = addedAt, sizeBytes = size), null
        )
        val entries = listOf(
            entry("a", 100L, 1L),
            entry("b", -1L, 99L),
            entry("c", 300L, 1L),
            entry("d", 300L, 2L),
            entry("e", 0L, 3L)
        )
        val sorted = MediaLibraryQuery.sort(entries, MediaSortOrder.SIZE_DESC)
        // 已知优先大到小(同大小按加入时间倒序), 未知垫底
        assertEquals(listOf("d", "c", "a", "e", "b"), sorted.map { it.item.key })
    }

    // ---- 任务3 PDF 页码直接跳转钳制纯逻辑 ----
    @Test fun pdfPageJumpClamps() {
        assertEquals(0, PdfPageJump.targetPage("1", 10))
        assertEquals(9, PdfPageJump.targetPage("10", 10))
        assertEquals(9, PdfPageJump.targetPage("999", 10))
        assertEquals(0, PdfPageJump.targetPage("0", 10))
        assertEquals(0, PdfPageJump.targetPage("-3", 10))
        assertEquals(4, PdfPageJump.targetPage(" 5 ", 10))
        assertNull(PdfPageJump.targetPage("", 10))
        assertNull(PdfPageJump.targetPage("abc", 10))
        assertNull(PdfPageJump.targetPage(null, 10))
        assertNull(PdfPageJump.targetPage("3", 0))
        assertNull(PdfPageJump.targetPage("3", -1))
        assertEquals(1, PdfPageJump.displayPage(0, 10))
        assertEquals(10, PdfPageJump.displayPage(99, 10))
        assertEquals(1, PdfPageJump.displayPage(0, 0))
    }
}
