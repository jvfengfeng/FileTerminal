package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第136批 PDF 书签/目录/页码边界纯逻辑单测（断言手工复算，见各断言注释）。
 *  纯逻辑无 org.json/Android 依赖，无需 Robolectric；保险箱上锁/解锁内存恢复在
 *  MediaLibraryPdfVaultTest（Robolectric）覆盖。 */
class BmeBatch136PdfBookmarkBoundaryTest {

    @Test fun containsPageClampSymmetricWithCurrentTotal() {
        val list = listOf(
            PdfBookmark(pageIndex = 19, totalPages = 20, createdAt = 2L),
            PdfBookmark(pageIndex = 5, totalPages = 20, createdAt = 1L)
        )
        // 文件已替换为共 10 页：旧页 19 已越界（19>=10），末页 9 不误亮
        assertFalse(PdfBookmarks.containsPage(list, pageIndex = 9, totalPages = 10))
        // 页 5 在新旧范围内 -> 命中
        assertTrue(PdfBookmarks.containsPage(list, pageIndex = 5, totalPages = 10))
        // CI #242 复核：当前总页未知（<=0）时查询页钳为 0（与 Batch135 MangaHighlightPages 同口径）；
        // 无页 0 书签 -> 不命中；含页 0 时命中（与 Manga 135 断言「当前总页未知仅页 0 命中」一致）
        assertFalse(PdfBookmarks.containsPage(list, pageIndex = 19, totalPages = 0))
        assertTrue(PdfBookmarks.containsPage(listOf(PdfBookmark(pageIndex = 0, totalPages = 20, createdAt = 0L), PdfBookmark(pageIndex = 5, totalPages = 20, createdAt = 1L)), pageIndex = 19, totalPages = 0))
        // 查询页负数钳到 0：无页 0 书签 -> 不命中
        assertFalse(PdfBookmarks.containsPage(list, pageIndex = -1, totalPages = 20))
    }

    @Test fun restoreAndDisplayFollowCurrentTotal() {
        val old = PdfBookmark(pageIndex = 19, totalPages = 20, createdAt = 2L)
        // 当前总页 10 已知：恢复钳到末页 9；展示总页取当前 10（不显示旧 20）
        assertEquals(9, PdfBookmarks.restorePage(old, currentTotalPages = 10))
        assertEquals(10, PdfBookmarks.displayTotal(old, currentTotalPages = 10))
        // 当前总页未知：回退书签自有口径
        assertEquals(19, PdfBookmarks.restorePage(old, currentTotalPages = 0))
        assertEquals(20, PdfBookmarks.displayTotal(old, currentTotalPages = 0))
        // 负页码书签 normalize 后为 0
        assertEquals(0, PdfBookmarks.restorePage(PdfBookmarks.normalize(PdfBookmark(pageIndex = -5, totalPages = 20, createdAt = 1L)), currentTotalPages = 10))
        // 自有总页为 0 且当前未知 -> 恢复 0、展示 0
        val noTotal = PdfBookmark(pageIndex = 3, totalPages = 0, createdAt = 1L)
        assertEquals(0, PdfBookmarks.restorePage(noTotal, currentTotalPages = 0))
        assertEquals(0, PdfBookmarks.displayTotal(noTotal, currentTotalPages = 0))
    }

    @Test fun removePageSymmetricAndAddClampDedupe() {
        val list = listOf(
            PdfBookmark(pageIndex = 19, totalPages = 20, createdAt = 2L),
            PdfBookmark(pageIndex = 5, totalPages = 20, createdAt = 1L),
            PdfBookmark(pageIndex = 9, totalPages = 10, createdAt = 3L)
        )
        // 按当前共 10 页删末页 9：仅删原始页 9<10 且钳制相等第 3 条；旧页 19 不被钳制相等误删
        val removed = PdfBookmarks.removePage(list, pageIndex = 9, totalPages = 10)
        assertEquals(listOf(19, 5), removed.map { it.pageIndex })
        // CI #242 复核：当前总页未知（<=0）时查询页钳为 0（与 Batch135 removePage 同口径）；
        // 删「页 0」：本表无页 0 书签 -> 原表不变；删页 5（当前总页 10）-> 仅剩旧页 19 与页 9
        assertEquals(listOf(19, 5, 9), PdfBookmarks.removePage(list, pageIndex = 0, totalPages = 0).map { it.pageIndex })
        assertEquals(listOf(19, 9), PdfBookmarks.removePage(list, pageIndex = 5, totalPages = 10).map { it.pageIndex })
        // 新增判重与钳制口径统一：页 99/共 10 钳到 9，与既有页 9 相等 -> 保留首条不双存
        val after = PdfBookmarks.add(listOf(PdfBookmark(pageIndex = 9, totalPages = 10, createdAt = 1L)), PdfBookmark(pageIndex = 99, totalPages = 10, createdAt = 2L))
        assertEquals(1, after.size)
        assertEquals(9, after[0].pageIndex)
        // 既有同页去重口径回归（Batch2）：页 7/共 40 首插保留，再加页 7/共 99 返回原表
        var dedupe = PdfBookmarks.add(emptyList(), PdfBookmark(7, 40, 700L))
        dedupe = PdfBookmarks.add(dedupe, PdfBookmark(7, 99, 900L))
        assertEquals(1, dedupe.size)
        assertEquals(40, dedupe[0].totalPages)
    }
}
