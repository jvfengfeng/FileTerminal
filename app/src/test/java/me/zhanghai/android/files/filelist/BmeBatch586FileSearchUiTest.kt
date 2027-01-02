package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第586批：文件搜索与结果界面 UI 复查纯逻辑（手工核算）。
// 1) searchFieldContentDescription586：搜索框中文标签读屏（基础句加筛选尾缀）。
// 2) shouldShowSearchFilterItem586：筛选入口恒可见。
// 3) formatBytes586 与 summaryLine：摘要字节格式化（与 CacheUsage.format 同算法）。
// 既有回归：542 结果行/副标题、502 三态与父路径、239 去总数、283 钳制、349 长词空提示、78 摘要空与类型。
class BmeBatch586FileSearchUiTest {

    @Test fun searchFieldContentDescription586Terms() {
        assertEquals("搜索文件名", SearchFilter.searchFieldContentDescription586(false))
        assertEquals("搜索文件名，筛选已启用", SearchFilter.searchFieldContentDescription586(true))
    }

    @Test fun shouldShowSearchFilterItem586Terms() {
        assertTrue(SearchFilter.shouldShowSearchFilterItem586(true))
        assertTrue(SearchFilter.shouldShowSearchFilterItem586(false))
        // 与展开态排序钮互斥分工不变（排序钮由界面 !expanded 控制，不在此函数）
        assertEquals(SearchFilter.shouldShowSearchFilterItem586(true), SearchFilter.shouldShowSearchFilterItem586(false))
    }

    @Test fun formatBytes586Terms() {
        assertEquals("0 B", SearchFilter.formatBytes586(0L))
        assertEquals("0 B", SearchFilter.formatBytes586(-5L))
        assertEquals("512 B", SearchFilter.formatBytes586(512L))
        assertEquals("1000 B", SearchFilter.formatBytes586(1000L))
        assertEquals("1023 B", SearchFilter.formatBytes586(1023L))
        assertEquals("1.0 KB", SearchFilter.formatBytes586(1024L))
        assertEquals("2.0 KB", SearchFilter.formatBytes586(2000L))
        assertEquals("1.0 MB", SearchFilter.formatBytes586(1048576L))
        assertEquals("1.9 GB", SearchFilter.formatBytes586(2000000000L))
    }

    @Test fun summaryLine586Terms() {
        assertEquals("", SearchFilter.summaryLine(SearchFilter.Filter()))
        assertEquals("图片", SearchFilter.summaryLine(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertEquals("大小 1000 B–2.0 KB", SearchFilter.summaryLine(SearchFilter.Filter(minBytes = 1000L, maxBytes = 2000L)))
        assertEquals("图片 · 大小 1000 B–2.0 KB", SearchFilter.summaryLine(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE, minBytes = 1000L, maxBytes = 2000L)))
        assertEquals(21, SearchFilter.summaryLine(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE, minBytes = 1000L, maxBytes = 2000L)).length)
        assertEquals("大小 1.9 GB–不限", SearchFilter.summaryLine(SearchFilter.Filter(minBytes = 2000000000L)))
        assertEquals("大小 0 B–不限", SearchFilter.summaryLine(SearchFilter.Filter(minBytes = 0L)))
        // 副标题同源整句含格式化摘要（542 回归加 586 格式化）
        assertEquals(
            "符合 2 项 · 大小 1000 B–2.0 KB",
            SearchFilter.subtitleLine("", 2, 5, SearchFilter.Filter(minBytes = 1000L, maxBytes = 2000L))
        )
    }

    @Test fun regression542_502_239_283_349_78() {
        // 542：结果行读屏与副标题整句不变
        assertEquals(
            "report.pdf，/storage/emulated/0/Download，2024-01-01 · 1.0 KB",
            SearchFilter.searchHitRowContentDescription542("report.pdf", "/storage/emulated/0/Download", "2024-01-01 · 1.0 KB")
        )
        assertEquals(
            "2 个文件夹 · 3 个文件 · 符合 2 项 · 图片",
            SearchFilter.searchSubtitleContentDescription542("2 个文件夹 · 3 个文件", 2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE))
        )
        // 502：副标题三态与父路径保尾不变
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(true, true))
        assertTrue(SearchFilter.shouldShowSearchSubtitle502(false, true))
        assertEquals("", SearchFilter.parentPathLine502("/"))
        assertEquals(40, SearchFilter.parentPathLine502("/" + "a".repeat(50)).length)
        // 239：无筛选只留基础计数不变
        assertEquals("基础", SearchFilter.subtitleLine("基础", 5, 5, SearchFilter.Filter()))
        // 283：计数钳制不变
        assertEquals(0, SearchFilter.clampShown(-1, 5))
        assertEquals(5, SearchFilter.clampShown(9, 5))
        assertEquals("符合 2 / 共 5 项", SearchFilter.countLine(2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        // 349：长词空提示中段截断不变
        assertEquals(24, SearchFilter.emptyHintQuery349("x".repeat(40)).length)
        assertEquals("短词", SearchFilter.emptyHintQuery349("  短词  "))
        // 78：空摘要与类型摘要不变（大小串随 586 格式化同步更新）
        assertEquals("", SearchFilter.summaryLine(SearchFilter.Filter()))
        assertEquals("图片", SearchFilter.summaryLine(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
    }
}
