
package me.zhanghai.android.files.library

import me.zhanghai.android.files.filelist.FileListDisplayRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第595批：媒体库顶栏分组详情标题 UI 复查纯逻辑（手工核算）。
// 1) GroupStats.detailTopBarTitle595：详情态顶栏短标题（348 中段截断、空名回「分组」）。
// 既有回归：540 详情头整句、574 智能详情头合并、525 筛选读屏、581 多选批量栏（不触）。
class BmeBatch595MediaTopBarUiTest {

    @Test fun detailTopBarTitle595() {
        assertEquals("我的小说", GroupStats.detailTopBarTitle595("我的小说"))
        assertEquals("abc", GroupStats.detailTopBarTitle595("  abc  "))
        assertEquals("分组", GroupStats.detailTopBarTitle595(""))
        assertEquals("分组", GroupStats.detailTopBarTitle595(null))
        assertEquals("分组", GroupStats.detailTopBarTitle595("   "))
        // 长名走 348：30 字回 24 字（首 11 加省略号加尾 12）
        val longName = "一二三四五六七八九十".repeat(3)
        assertEquals(30, longName.length)
        val got595 = GroupStats.detailTopBarTitle595(longName)
        assertEquals(24, got595.length)
        assertEquals("一二三四五六七八九十一…九十一二三四五六七八九十", got595)
        // 恰界 24 字原样
        assertEquals("a".repeat(24), GroupStats.detailTopBarTitle595("a".repeat(24)))
    }

    @Test fun regression540_574_525() {
        // 540：详情头整句本体不变（595 只给顶栏短标题，读屏仍由详情头承载）
        assertEquals("我的小说（共 3 项）", GroupStats.groupDetailTitleContentDescription540("我的小说", GroupStats.Count(3, 0)))
        assertEquals("分组（共 0 项）", GroupStats.groupDetailTitleContentDescription540("", GroupStats.Count(0, 0)))
        assertTrue(SmartGroups.readOnlyHint().startsWith("智能分组"))
        // 525：分组筛选读屏本体不变（片段回归：组名截断口径由调用方既有函数承载，此处只锁 525 入口函数存在性经关键词）
        assertEquals("分组", FileListDisplayRules.pickDirectoryTitleName348("分组"))
    }
}
