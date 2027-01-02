package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第542批：文件搜索界面 UI 复查纯逻辑（手工核算）。
// 1) searchHitRowContentDescription542：搜索行读屏拼完整文件名+完整父路径+基础副行，根目录不带目录段。
// 2) searchSubtitleContentDescription542：计数副标题整句与 subtitleLine 同源。
// 既有口径回归：502 副行保尾截断与三态、239 副标题去总数重复、349 长词空提示、283 计数钳制。
class BmeBatch542FileSearchUiTest {

    @Test fun hitRowContentDescription() {
        // 手工核算：名，父路径，基础段（各类 trim）；根直属不带目录；空段过滤；全空空串
        assertEquals(
            "report.pdf，/storage/emulated/0/Download，2024-01-01 · 1.0 KB",
            SearchFilter.searchHitRowContentDescription542("report.pdf", "/storage/emulated/0/Download", "2024-01-01 · 1.0 KB")
        )
        assertEquals(
            "report.pdf，2024-01-01 · 1.0 KB",
            SearchFilter.searchHitRowContentDescription542(" report.pdf ", "/", " 2024-01-01 · 1.0 KB ")
        )
        assertEquals(
            "report.pdf，/a/b",
            SearchFilter.searchHitRowContentDescription542("report.pdf", "/a/b/", "")
        )
        assertEquals(
            "/a/加密目录 · 加密",
            SearchFilter.searchHitRowContentDescription542("", "/a/加密目录", "加密")
        )
        assertEquals("", SearchFilter.searchHitRowContentDescription542(null, null, null))
        assertEquals("", SearchFilter.searchHitRowContentDescription542("  ", "/", "  "))
        // 长父路径读屏回完整原值（视觉 502 行内保尾截 40 字，不在此口径截断）
        val longParent = "/" + "a".repeat(50)
        assertEquals(51, longParent.length)
        assertEquals(
            "x.txt，" + longParent + "，1 KB",
            SearchFilter.searchHitRowContentDescription542("x.txt", longParent, "1 KB")
        )
        // 视觉 502 截断形与读屏完整形分离：同一长路径行内拼串只含尾 39 字、读屏含全路径
        val visual = SearchFilter.searchResultDescription502(longParent, "1 KB", " · ")
        assertTrue(visual.length <= 46)
        assertFalse(visual.contains(longParent))
    }

    @Test fun subtitleContentDescription() {
        // 手工核算：与 subtitleLine 同句——基础计数 · 符合数（有筛选）· 筛选摘要（非空时）
        assertEquals(
            "2 个文件夹 · 3 个文件",
            SearchFilter.searchSubtitleContentDescription542("2 个文件夹 · 3 个文件", 5, 5, SearchFilter.Filter())
        )
        assertEquals(
            "2 个文件夹 · 3 个文件 · 符合 2 项 · 图片",
            SearchFilter.searchSubtitleContentDescription542("2 个文件夹 · 3 个文件", 2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE))
        )
        // 基础串空白/null 同 subtitleLine 口径（仅符合段与摘要段），负计数钳零（283）
        assertEquals(
            "符合 0 项 · 图片",
            SearchFilter.searchSubtitleContentDescription542(null, -2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE))
        )
        assertEquals(
            SearchFilter.subtitleLine("基础", 1, 4, SearchFilter.Filter(kind = SearchFilter.Kind.VIDEO)),
            SearchFilter.searchSubtitleContentDescription542("基础", 1, 4, SearchFilter.Filter(kind = SearchFilter.Kind.VIDEO))
        )
    }

    @Test fun regression502_239_283_349() {
        // 502：副标题三态与父路径保尾逐值不变
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(true, true))
        assertTrue(SearchFilter.shouldShowSearchSubtitle502(false, true))
        assertEquals("", SearchFilter.parentPathLine502("/"))
        assertEquals(40, SearchFilter.parentPathLine502("/" + "a".repeat(50)).length)
        assertEquals("/a/b · 2024-01-01 · 1.0 KB", SearchFilter.searchResultDescription502("/a/b", "2024-01-01 · 1.0 KB", " · "))
        // 239：无筛选只留基础计数不重复共总数；有筛选补符合数逐值不变
        assertEquals("基础", SearchFilter.subtitleLine("基础", 5, 5, SearchFilter.Filter()))
        assertEquals("基础 · 符合 2 项", SearchFilter.subtitleLine("基础", 2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE).copy(kind = SearchFilter.Kind.ALL, minBytes = 1L)))
        // 283：计数钳制逐值不变
        assertEquals(0, SearchFilter.clampShown(-1, 5))
        assertEquals(5, SearchFilter.clampShown(9, 5))
        assertEquals("符合 2 / 共 5 项", SearchFilter.countLine(2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        // 349：长词空提示中段截断逐值不变（24 字上限）
        assertEquals(24, SearchFilter.emptyHintQuery349("x".repeat(40)).length)
        assertEquals("短词", SearchFilter.emptyHintQuery349("  短词  "))
    }
}
