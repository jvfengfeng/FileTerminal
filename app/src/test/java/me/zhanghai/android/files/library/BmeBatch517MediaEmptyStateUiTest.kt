package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第517批：媒体库空状态与无结果界面纯逻辑（手工核算）。
// 1) 全局搜索无结果回显关键词（空词回退旧句、零条目走无内容态）。
// 2) 未分组筛选空选路：条目全在分组内报去分组看，余支与 273 三态逐字一致。
// 3) 最近区空状态：去重后空而原始非空报已在继续专区，原始空报还没有记录。
// 既有口径回归：273 三态、257 去重、458 扫描/选中行、434 标题计数。
class BmeBatch517MediaEmptyStateUiTest {

    @Test fun globalSearchNoResultEchoesQuery() {
        assertEquals("没有匹配「三体」的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchNoResultLine517("三体", 5))
        assertEquals("没有匹配「三体」的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchNoResultLine517("  三体  ", 5))
        assertEquals("没有匹配的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchNoResultLine517("", 5))
        assertEquals("没有匹配的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchNoResultLine517(null, 5))
        assertEquals("还没有可搜索的条目。先在媒体库添加内容后再试。", DialogText.globalSearchNoResultLine517("三体", 0))
        assertEquals("还没有可搜索的条目。先在媒体库添加内容后再试。", DialogText.globalSearchNoResultLine517("三体", -3))
    }

    @Test fun ungroupedEmptyLine517Routing() {
        assertEquals("没有符合条件，条目都在分组里。清空筛选查看全部分组，或打开分组查看。", DialogText.ungroupedEmptyLine517(true, true, true))
        assertEquals("没有符合条件的条目。清空搜索或切换筛选项试试。", DialogText.ungroupedEmptyLine517(true, false, true))
        assertEquals("没有符合条件的条目。清空搜索或切换筛选项试试。", DialogText.ungroupedEmptyLine517(true, true, false))
        assertEquals("该作用域还没有条目。先在媒体库添加内容。", DialogText.ungroupedEmptyLine517(false, true, true))
        assertEquals("还没有未分组的文件。", DialogText.ungroupedEmptyLine517(false, false, false))
        // inGroupsOnly 需 hasFilter 与 scopeEmpty 同真才生效，余支逐字回 273
        assertEquals(DialogText.ungroupedEmptyLine(false, false), DialogText.ungroupedEmptyLine517(false, false, true))
    }

    @Test fun recentEmptyLine517DedupAware() {
        assertEquals("还没有记录。阅读小说、观看视频后会自动出现在这里。", DialogText.recentEmptyLine517(false, 0))
        assertEquals("还没有记录。在保险箱内阅读小说、漫画或观看视频后会自动出现在这里。", DialogText.recentEmptyLine517(true, 0))
        assertEquals("记录都在上方「继续观看/阅读」里。读完或清除进度后会回到这里。", DialogText.recentEmptyLine517(false, 3))
        assertEquals("记录都在上方「继续观看/阅读」里。读完或清除进度后会回到这里。", DialogText.recentEmptyLine517(true, 1))
        // 负数按原始空处理
        assertEquals("还没有记录。阅读小说、观看视频后会自动出现在这里。", DialogText.recentEmptyLine517(false, -2))
    }

    @Test fun regression273_257_458_434() {
        assertEquals("没有符合条件的条目。清空搜索或切换筛选项试试。", DialogText.ungroupedEmptyLine(true, false))
        assertEquals("该作用域还没有条目。先在媒体库添加内容。", DialogText.ungroupedEmptyLine(false, true))
        assertEquals("", DialogText.scanProgressLine458("小说", 0, 0, false, false))
        assertEquals("已选 2 / 5 项", DialogText.importSelectedLine458(2, 5))
        assertEquals("全局搜索 · 5 项", DialogText.globalSearchTitle434(5, false))
        assertTrue(DialogText.globalSearchNoResultLine517("xyz", 5).contains("xyz"))
        assertFalse(DialogText.globalSearchNoResultLine517("", 5).contains("「」"))
    }
}