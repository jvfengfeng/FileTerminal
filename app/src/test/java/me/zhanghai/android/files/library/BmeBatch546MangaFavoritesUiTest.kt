package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第546批：漫画收藏页（媒体库收藏筛选/置顶/统计）纯逻辑（手工核算）。
// 无独立漫画收藏页：收藏查看面为媒体库按 TYPE_MANGA 作用域 + FAVORITES 状态筛选 + 收藏置顶 + 卡片收藏菜单。
// 1) filterChipStateDescription546：收藏筛选态回「收藏筛选，已选中/未选中」，非收藏回空串。
// 2) summaryContentDescription546：总览收藏行与 summaryLine 同源整句、负钳零。
// 既有口径回归：28 FavoriteStats 计数与完成率、525 标签/分组读屏、503 菜单项、451 工具栏状态行。
class BmeBatch546MangaFavoritesUiTest {

    @Test fun filterChipStateDescription546() {
        // 收藏筛选两态手工核算
        assertEquals("收藏筛选，已选中", LibrarySearchBarUi.filterChipStateDescription546("收藏", true))
        assertEquals("收藏筛选，未选中", LibrarySearchBarUi.filterChipStateDescription546("收藏", false))
        // trim 后仍认收藏；其余筛选回空串由调用方不设（框架选中态承载）
        assertEquals("收藏筛选，已选中", LibrarySearchBarUi.filterChipStateDescription546(" 收藏 ", true))
        assertEquals("", LibrarySearchBarUi.filterChipStateDescription546("全部", true))
        assertEquals("", LibrarySearchBarUi.filterChipStateDescription546("已读完", false))
        assertEquals("", LibrarySearchBarUi.filterChipStateDescription546(null, true))
        assertEquals("", LibrarySearchBarUi.filterChipStateDescription546("", true))
        // 与收藏置顶不混：置顶开关文案不等于筛选「收藏」，回空串（界面置顶走独立排序态句）
        assertEquals("", LibrarySearchBarUi.filterChipStateDescription546("收藏置顶", true))
    }

    @Test fun summaryContentDescription546() {
        // 与 summaryLine 同源逐值
        assertEquals("收藏 3 项 · 已读完 1 · 完成率 33%", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(3, 1)))
        assertEquals(FavoriteStats.summaryLine(FavoriteStats.Count(3, 1)), FavoriteStats.summaryContentDescription546(FavoriteStats.Count(3, 1)))
        assertEquals("收藏 1 项 · 完成率 0%", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(1, 0)))
        assertEquals("收藏 2 项 · 已读完 2 · 完成率 100%", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(2, 2)))
        // 空收藏只回收藏 0 项（28 守卫）；负计数钳零不报负数
        assertEquals("收藏 0 项", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(0, 0)))
        assertEquals("收藏 0 项", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(-2, -1)))
        assertEquals("收藏 3 项 · 已读完 0 · 完成率 0%", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(3, -1)))
    }

    @Test fun regression28_525_503_451() {
        // 28：计数、作用域隔离、完成率不变
        assertEquals("收藏 3 项 · 已读完 1", FavoriteStats.lineOf(FavoriteStats.Count(3, 1)))
        assertEquals(33, FavoriteStats.percentOf(FavoriteStats.Count(3, 1)))
        assertEquals("收藏 0 项", FavoriteStats.summaryLine(FavoriteStats.Count(0, 0)))
        // 作用域：local 只非保险箱、vault 只 v:（构造条目复用 28 同法）
        fun entry(key: String, favorite: Boolean, finished: Boolean = false): MediaEntry {
            // 590CI: MediaProgress 签名 (key,type,title,value,extra,updatedAt)——旧写法把 10L 塞进 title 位且缺 extra/updatedAt；补正后 finished 以 percent=100 同源判定（value=total=10）
            val prog = if (finished) MediaProgress(key = key, type = "manga", title = "manga", value = 10L, extra = null, updatedAt = 1L, total = 10L) else null
            return MediaEntry(MediaItem(key, "manga", key, 0L, favorite = favorite), prog)
        }
        val mixed = listOf(entry("f:/a", true, true), entry("v:n1", true, true), entry("v:n2", false))
        assertEquals(FavoriteStats.Count(1, 1), FavoriteStats.scopedCounts(mixed, "local"))
        assertEquals(FavoriteStats.Count(1, 1), FavoriteStats.scopedCounts(mixed, "vault"))
        assertEquals(FavoriteStats.Count(1, 1), FavoriteStats.scopedCounts(mixed, "anything"))
        // 525：标签/分组读屏不变
        assertEquals("长标签名，5 项", LibrarySearchBarUi.tagChipContentDescription525("长标签名", 5))
        assertEquals("", LibrarySearchBarUi.tagChipContentDescription525("", 5))
        assertEquals("分组筛选：我的组", LibrarySearchBarUi.groupFilterContentDescription525("我的组"))
        // 503：继续卡菜单收藏项在场谓词不变（有条目承载时显示收藏/取消收藏）
        assertTrue(CardInfoDedup.recentCardHasStatusActions503(true))
        assertFalse(CardInfoDedup.recentCardHasStatusActions503(false))
        // 451：多选收口状态行不变
        assertEquals("", LibrarySearchBarUi.toolbarStatsText451(3, 1, 1, 2, 50, 0L, "", true))
        assertTrue(LibrarySearchBarUi.toolbarStatsText451(3, 1, 1, 0, 0, 0L, "", false).startsWith("共 3 项"))
    }
}
