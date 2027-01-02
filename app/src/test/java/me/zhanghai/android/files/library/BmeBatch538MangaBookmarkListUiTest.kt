package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

// 第538批：漫画阅读器书签列表（目录抽屉面）UI 复查纯逻辑（手工核算）。
// 注：本应用漫画无独立目录抽屉，顶栏「书签列表」弹窗即本批列表面，不虚构新抽屉。
// 1) bookmarkScrollTarget538：打开落到首个当前页书签下标，与 isCurrentBookmarkPage432 同源。
// 2) bookmarkRowContentDescription538：行读屏拼完整页行+当前页词+备注摘要+时间。
// 既有口径回归：396 页行圆点、461 删除钮读屏与时间行、432 当前页判定。
class BmeBatch538MangaBookmarkListUiTest {

    private fun bm(page: Int) = MangaBookmark(page, 20, 0L)

    @Test fun scrollTarget() {
        // 手工核算：list=[0,4,9]，当前页4（总20）->首个当前命中下标1
        val list = listOf(bm(0), bm(4), bm(9))
        assertEquals(1, MangaHighlightPages.bookmarkScrollTarget538(list, 4, 20))
        assertEquals(0, MangaHighlightPages.bookmarkScrollTarget538(list, 0, 20))
        assertEquals(2, MangaHighlightPages.bookmarkScrollTarget538(list, 9, 20))
        // 无当前命中回 -1（落首行）
        assertEquals(-1, MangaHighlightPages.bookmarkScrollTarget538(list, 5, 20))
        // 空集回 -1
        assertEquals(-1, MangaHighlightPages.bookmarkScrollTarget538(emptyList(), 4, 20))
        // 无总页（0/负）回 -1，与 432 未知总页不判当前同源
        assertEquals(-1, MangaHighlightPages.bookmarkScrollTarget538(list, 4, 0))
        assertEquals(-1, MangaHighlightPages.bookmarkScrollTarget538(list, 4, -3))
        // 旧越界书签不误判当前（19 不在总10内不命中，432 口径）
        assertEquals(-1, MangaHighlightPages.bookmarkScrollTarget538(listOf(bm(19)), 9, 10))
        // 当前页越界钳到末页：当前99钳9（总10内9）命中下标0
        assertEquals(0, MangaHighlightPages.bookmarkScrollTarget538(listOf(bm(9)), 99, 10))
        // 重复恢复页取首个下标
        assertEquals(0, MangaHighlightPages.bookmarkScrollTarget538(listOf(bm(4), bm(4)), 4, 20))
    }

    @Test fun rowContentDescription() {
        // 手工核算：当前页 -> 页行+，当前页，再拼备注、时间（全角逗号连接）
        assertEquals(
            "第 5 页 / 共 20 页，当前页，主角登场，03-05 12:30",
            MangaHighlightPages.bookmarkRowContentDescription538("第 5 页 / 共 20 页", "主角登场", "03-05 12:30", true)
        )
        // 非当前页不带当前页词
        assertEquals(
            "第 5 页 / 共 20 页，主角登场，03-05 12:30",
            MangaHighlightPages.bookmarkRowContentDescription538("第 5 页 / 共 20 页", "主角登场", "03-05 12:30", false)
        )
        // 备注/时间空白只拼页行；各字段 trim
        assertEquals(
            "第 5 页，当前页",
            MangaHighlightPages.bookmarkRowContentDescription538("  第 5 页  ", "  ", null, true)
        )
        assertEquals(
            "第 5 页",
            MangaHighlightPages.bookmarkRowContentDescription538("第 5 页", "", "  ", false)
        )
        // 全空回空串；页行空时当前页词不单独成词（不出现行首逗号）
        assertEquals("", MangaHighlightPages.bookmarkRowContentDescription538(null, null, null, false))
        assertEquals("", MangaHighlightPages.bookmarkRowContentDescription538("", null, null, true))
        assertEquals("主角登场", MangaHighlightPages.bookmarkRowContentDescription538("", "主角登场", null, true))
        assertEquals("", MangaHighlightPages.bookmarkRowContentDescription538("", "  ", "  ", false))
    }

    @Test fun regression396_461_432() {
        // 396：页行圆点与当前判定逐值不变
        assertEquals("● 第 5 页 / 共 20 页", MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", true))
        assertEquals("第 5 页 / 共 20 页", MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", false))
        // 461：删除钮按页读屏与时间行圆点逐值不变
        assertEquals("删除第 13 页书签", MangaHighlightPages.deleteBookmarkLabel461(12))
        assertEquals("删除第 1 页书签", MangaHighlightPages.deleteBookmarkLabel461(-1))
        assertEquals("● 03-05 12:30", MangaHighlightPages.bookmarkTimeText461("03-05 12:30", true))
        assertEquals("03-05 12:30", MangaHighlightPages.bookmarkTimeText461("03-05 12:30", false))
        // 432：当前判定逐值不变（未知总页不判当前、他页不判当前）
        assertEquals(true, MangaHighlightPages.isCurrentBookmarkPage432(bm(4), 4, 20))
        assertEquals(false, MangaHighlightPages.isCurrentBookmarkPage432(bm(4), 5, 20))
        assertEquals(false, MangaHighlightPages.isCurrentBookmarkPage432(bm(4), 4, 0))
    }
}
