package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

// 第540批：媒体库分组详情页 UI 复查纯逻辑（手工核算）。
// 1) groupDetailTitleContentDescription540：详情头整句读屏，计数与 426 标题同源。
// 2) cardTitleContentDescription540：卡片标题整值读屏，视觉行数省略不变。
// 既有口径回归：426 详情标题/卡片行、lineOf 计数、393 组内标记行。
class BmeBatch540MediaGroupDetailUiTest {

    @Test fun detailTitleContentDescription() {
        // 手工核算：与 groupDetailTitle426 同句——名（共 N 项 · 已读完 M），空名回分组，名 trim
        assertEquals(
            "我的分组（共 5 项 · 已读完 2）",
            GroupStats.groupDetailTitleContentDescription540("我的分组", GroupStats.Count(5, 2))
        )
        assertEquals(
            "分组（共 0 项）",
            GroupStats.groupDetailTitleContentDescription540("  ", GroupStats.Count(0, 0))
        )
        assertEquals(
            "分组（共 0 项）",
            GroupStats.groupDetailTitleContentDescription540(null, GroupStats.Count(0, 0))
        )
        assertEquals(
            "A（共 1 项）",
            GroupStats.groupDetailTitleContentDescription540(" A ", GroupStats.Count(1, 0))
        )
        // 长名读屏保完整名（视觉单行省略，不在此口径截断）
        val longName = "收藏的小说合集很长很长很长分组名称"
        assertEquals(
            longName + "（共 12 项 · 已读完 12）",
            GroupStats.groupDetailTitleContentDescription540(longName, GroupStats.Count(12, 12))
        )
        // 与视觉标题逐字同源（同一 426 函数）
        assertEquals(
            GroupStats.groupDetailTitle426("我的分组", GroupStats.Count(5, 2)),
            GroupStats.groupDetailTitleContentDescription540("我的分组", GroupStats.Count(5, 2))
        )
    }

    @Test fun cardTitleContentDescription() {
        // 手工核算：非空回 trim 整值，空/纯空白/null 回空串
        assertEquals("长安的荔枝", CardInfoDedup.cardTitleContentDescription540("长安的荔枝"))
        assertEquals("长安的荔枝", CardInfoDedup.cardTitleContentDescription540("  长安的荔枝  "))
        assertEquals("", CardInfoDedup.cardTitleContentDescription540(""))
        assertEquals("", CardInfoDedup.cardTitleContentDescription540("   "))
        assertEquals("", CardInfoDedup.cardTitleContentDescription540(null))
        // 长标题整值回读屏（视觉仍按设置行数省略，不在此口径截断）
        val longTitle = "一个非常非常长的书名需要完整读出来才行"
        assertEquals(longTitle, CardInfoDedup.cardTitleContentDescription540(longTitle))
    }

    @Test fun regression426_393() {
        // 426：卡片行与详情标题逐值不变
        assertEquals("共 5 项 · 已读完 2", GroupStats.groupCardLine426(GroupStats.Count(5, 2)))
        assertEquals("共 5 项", GroupStats.groupCardLine426(GroupStats.Count(5, 0)))
        assertEquals("共 0 项", GroupStats.lineOf(GroupStats.Count(0, 0)))
        assertEquals("分组（共 3 项）", GroupStats.groupDetailTitle426("", GroupStats.Count(3, 0)))
        assertEquals(40, GroupStats.percentOf(GroupStats.Count(5, 2)))
        // 393：组内卡标记行同文同序不变（本批不改卡面信息行）
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.groupMarkLine393(true, true))
        assertEquals("", CardInfoDedup.groupMarkLine393(false, false))
        // 393：进度行已读完三字口径不变
        assertEquals("已读完", CardInfoDedup.progressLineText393(42, true))
        assertEquals("进度 42%", CardInfoDedup.progressLineText393(42, false))
    }
}
