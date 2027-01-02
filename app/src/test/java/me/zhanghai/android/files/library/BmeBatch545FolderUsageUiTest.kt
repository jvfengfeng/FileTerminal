package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第545批：文件夹占用分析界面纯逻辑（手工核算）。
// 1) childLineContentDescription545：完整名 + 大小 + 占比 + 条目数段，空名只拼大小占比段。
// 2) summaryContentDescription545 / scanningContentDescription545：总览与扫描行与视觉同源整句。
// 既有口径回归：141 饱和聚合与独立舍入、percentNote、summaryText 守卫、ratio 钳制。
class BmeBatch545FolderUsageUiTest {

    @Test fun childLineContentDescription545() {
        // 手工核算：FolderUsage.sizeText 复用 CacheUsage.format（1536 -> 1.5 KB）、percentText 1/3 -> 33.3%
        assertEquals(
            "长标题文件夹，1.5 KB，33.3%，含 2 个文件、1 个文件夹",
            FolderUsage.childLineContentDescription545("长标题文件夹", 1536L, 4608L, 2, 1)
        )
        // 恰 1/2 -> 50.0%；条目数合计为 0 不拼含段
        assertEquals(
            "a.zip，512 B，50.0%",
            FolderUsage.childLineContentDescription545("a.zip", 512L, 1024L, 0, 0)
        )
        // 空名只留大小占比段；负 bytes 按 sizeText 钳 0 B、占比 0.0%
        assertEquals(
            "0 B，0.0%",
            FolderUsage.childLineContentDescription545("", -10L, 1000L, 0, 0)
        )
        assertEquals(
            "0 B，0.0%，含 0 个文件、3 个文件夹",
            FolderUsage.childLineContentDescription545(null, 0L, 1000L, -1, 3)
        )
        // 名字空白 trim；总大小非正占比 0.0%（ratio 守卫）
        assertEquals(
            "b，2.0 KB，0.0%",
            FolderUsage.childLineContentDescription545("  b  ", 2048L, 0L, 0, 0)
        )
        // 长名读屏回完整原值（视觉 1 行省略，不在此口径截断）
        val longName = "x".repeat(60)
        assertEquals(
            longName + "，0 B，0.0%",
            FolderUsage.childLineContentDescription545(longName, 0L, 0L, 0, 0)
        )
    }

    @Test fun summaryAndScanning545() {
        // 总览整句与 summaryText 同源逐值
        assertEquals(
            FolderUsage.summaryText(1536L, 2, 1, 0),
            FolderUsage.summaryContentDescription545(1536L, 2, 1, 0)
        )
        assertEquals(
            "共 1.5 KB，2 个文件，1 个文件夹",
            FolderUsage.summaryContentDescription545(1536L, 2, 1, 0)
        )
        assertEquals(
            "共 1.5 KB，2 个文件，1 个文件夹（跳过 2 个无权访问的子目录）",
            FolderUsage.summaryContentDescription545(1536L, 2, 1, 2)
        )
        // 扫描行：正常拼、负钳零、零原样
        assertEquals("正在统计，已扫描 200 项…", FolderUsage.scanningContentDescription545(200))
        assertEquals("正在统计，已扫描 0 项…", FolderUsage.scanningContentDescription545(0))
        assertEquals("正在统计，已扫描 0 项…", FolderUsage.scanningContentDescription545(-5))
    }

    @Test fun regression141() {
        // 141：饱和聚合（正数溢出钳 MAX、负按 0）、percentNote 与独立舍入不变
        assertEquals(9223372036854775807L, CacheUsage.saturatingAdd(Long.MAX_VALUE, 1L))
        assertEquals(5L, CacheUsage.saturatingAdd(-3L, 5L))
        assertEquals("33.3%", FolderUsage.percentText(1L, 3L))
        assertEquals("66.7%", FolderUsage.percentText(2L, 3L))
        assertEquals("100.0%", FolderUsage.percentText(3L, 3L))
        assertEquals("百分比为各项独立计算，合计可能因四舍五入略有偏差", FolderUsage.percentNote())
        // ratio 守卫：总量非正或子项非正回 0f，超总量钳 1f（既有口径）
        assertEquals(0f, FolderUsage.ratio(0L, 100L))
        assertEquals(0f, FolderUsage.ratio(10L, 0L))
        assertEquals(1f, FolderUsage.ratio(200L, 100L))
        // summaryText 跳过段守卫不变
        assertEquals("共 0 B，0 个文件，0 个文件夹", FolderUsage.summaryText(0L, 0, 0, 0))
        assertTrue(FolderUsage.summaryText(0L, 0, 0, 1).contains("跳过 1 个"))
    }
}
