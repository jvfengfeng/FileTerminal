package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch23Test {

    // ---- 任务 1 漫画书签导出文本与脱敏（本地含书名，保险箱只页码） ----
    @Test fun mangaBookmarkExportRules() {
        val a = MangaBookmark(pageIndex = 4, totalPages = 20, createdAt = 1L)
        val b = MangaBookmark(pageIndex = 0, totalPages = 0, createdAt = 2L)
        val neg = MangaBookmark(pageIndex = -3, totalPages = -1, createdAt = 3L)
        // 单行：页码 1 基显示；totalPages>0 才附总页数；负页码与负总页规范化后为第 1 页且不附总页
        assertEquals("- 第 5 页 / 共 20 页", MangaBookmarkExport.lineOf(a))
        assertEquals("- 第 1 页", MangaBookmarkExport.lineOf(b))
        assertEquals("- 第 1 页", MangaBookmarkExport.lineOf(neg))
        // 整份清单：本地首行含书名与计数；保险箱首行恒通用标题、不含书名
        val localText = MangaBookmarkExport.format("f:/m/a", "我的漫画", listOf(a, b))
        assertTrue(localText.startsWith("漫画书签清单：我的漫画（共 2 项）"))
        assertTrue(localText.contains("- 第 5 页 / 共 20 页"))
        assertTrue(localText.contains("- 第 1 页"))
        val vaultText = MangaBookmarkExport.format("v:secret", "机密漫画名", listOf(a))
        assertTrue(vaultText.startsWith("保险箱漫画书签清单（共 1 项）"))
        assertFalse(vaultText.contains("机密漫画名"))
        assertTrue(vaultText.contains("- 第 5 页 / 共 20 页"))
        // 空清单与空白书名回退（空白仅判前缀，避免 trim 口径误判）
        assertEquals("漫画书签清单：空漫画（共 0 项）\n暂无书签。", MangaBookmarkExport.format("f:/m/x", "空漫画", emptyList()))
        // 手算口径：format 对空白书名走 ifBlank 回退「未命名」（保留空格直拼会误导），故首行为 漫画书签清单：未命名（共 1 项）
        assertTrue(MangaBookmarkExport.format("f:/m/x", "  ", listOf(b)).startsWith("漫画书签清单：未命名（共 1 项）"))
        assertTrue(MangaBookmarkExport.isVaultKey("v:1"))
        assertFalse(MangaBookmarkExport.isVaultKey("f:/a"))
    }

    // ---- 任务 2 预计阅读时长纯逻辑（手算口径：ceil 分钟、进度钳制、剩余字数向下取整） ----
    @Test fun readingTimeEstimateRules() {
        // 钳制：NaN/负/>1 进度、负字数、cpm<1 按 1 计
        assertEquals(0f, ReadingTimeEstimate.clampProgress(Float.NaN), 0.0001f)
        assertEquals(0f, ReadingTimeEstimate.clampProgress(-0.5f), 0.0001f)
        assertEquals(1f, ReadingTimeEstimate.clampProgress(1.5f), 0.0001f)
        assertEquals(0L, ReadingTimeEstimate.clampChars(-10L))
        assertEquals(1000L, ReadingTimeEstimate.remainingChars(1000L, 0f))
        assertEquals(0L, ReadingTimeEstimate.remainingChars(1000L, 1f))
        assertEquals(500L, ReadingTimeEstimate.remainingChars(1000L, 0.5f))
        // 1000×(1-0.333)=667.0（Float 0.333f≈0.33300001，Double 乘法约 666.9999 向下取整 666）——按整型手算口径取 0.25 避开浮点边界
        assertEquals(750L, ReadingTimeEstimate.remainingChars(1000L, 0.25f))
        assertEquals(1000L, ReadingTimeEstimate.remainingChars(1000L, -1f))
        assertEquals(0L, ReadingTimeEstimate.remainingChars(1000L, 2f))
        assertEquals(0L, ReadingTimeEstimate.remainingChars(-5L, 0f))
        // 分钟 ceil：0 字 0 分钟；1 字 1 分钟；恰满一分钟 1；多 1 字进位 2；默认 500 字/分
        assertEquals(0L, ReadingTimeEstimate.minutesOf(0L))
        assertEquals(1L, ReadingTimeEstimate.minutesOf(1L))
        assertEquals(1L, ReadingTimeEstimate.minutesOf(500L))
        assertEquals(2L, ReadingTimeEstimate.minutesOf(501L))
        assertEquals(2L, ReadingTimeEstimate.minutesOf(1000L))
        // 手算口径：cpm 钳制下限为 1（0=>按 1 字/分），ceil(100/1)=100 分钟
        assertEquals(100L, ReadingTimeEstimate.minutesOf(100L, 0))
        // 全书/剩余分钟（默认档）
        assertEquals(2L, ReadingTimeEstimate.totalMinutes(1000L))
        assertEquals(1L, ReadingTimeEstimate.remainingMinutes(1000L, 0.5f))
        assertEquals(0L, ReadingTimeEstimate.remainingMinutes(1000L, 1f))
        // 文案：<60「约 X 分钟」；整小时「约 H 小时」；带余数「约 H 小时 M 分钟」；负值钳制
        assertEquals("约 0 分钟", ReadingTimeEstimate.formatMinutes(0L))
        assertEquals("约 59 分钟", ReadingTimeEstimate.formatMinutes(59L))
        assertEquals("约 1 小时", ReadingTimeEstimate.formatMinutes(60L))
        assertEquals("约 1 小时 1 分钟", ReadingTimeEstimate.formatMinutes(61L))
        assertEquals("约 2 小时 30 分钟", ReadingTimeEstimate.formatMinutes(150L))
        assertEquals("约 0 分钟", ReadingTimeEstimate.formatMinutes(-30L))
        // estimate 聚合字段一致
        val est = ReadingTimeEstimate.estimate(1000L, 0.5f)
        assertEquals(1000L, est.totalChars)
        assertEquals(500L, est.remainingChars)
        assertEquals(2L, est.totalMinutes)
        assertEquals(1L, est.remainingMinutes)
        assertEquals(500, ReadingTimeEstimate.DEFAULT_CPM)
    }

    // ---- 任务 3 分组清单导出与脱敏（复用 LibraryExportList 行口径） ----
    @Test fun groupExportListRules() {
        val local = MediaEntry(MediaItem(key = "f:/a", type = "novel", title = "本地书", addedAt = 1L), MediaProgress(key = "f:/a", type = "novel", title = "本地书", value = 3, extra = null, updatedAt = 1L, total = 10))
        val vault = MediaEntry(MediaItem(key = "v:secret", type = "manga", title = "机密标题", addedAt = 2L, note = "机密备注", tags = listOf("机密标签")), MediaProgress(key = "v:secret", type = "manga", title = "机密标题", value = 5, extra = null, updatedAt = 2L, total = 20))
        // 本地分组首行含分组名；本地条目含标题+类型+进度；保险箱条目只类型+进度、不含标题/备注/标签
        val localText = GroupExportList.format("local", "我的分组", listOf(local, vault))
        assertTrue(localText.startsWith("分组清单：我的分组（共 2 项，本地 1 项，保险箱 1 项）"))
        assertTrue(localText.contains("[小说] 本地书"))
        assertTrue(localText.contains("进度 3/10（30%）"))
        assertTrue(localText.contains("[漫画] 保险箱条目"))
        assertTrue(localText.contains("进度 5/20（25%）"))
        assertFalse(localText.contains("机密标题"))
        assertFalse(localText.contains("机密备注"))
        assertFalse(localText.contains("机密标签"))
        // 保险箱分组首行恒通用标题、不含分组名
        val vaultText = GroupExportList.format("vault", "机密分组名", listOf(vault))
        assertTrue(vaultText.startsWith("保险箱分组清单：共 1 项（本地 0 项，保险箱 1 项）"))
        assertFalse(vaultText.contains("机密分组名"))
        assertFalse(vaultText.contains("机密标题"))
        // 空分组只输出统计头；空白分组名回退（仅判前缀）
        assertEquals("分组清单：空分组（共 0 项，本地 0 项，保险箱 0 项）", GroupExportList.format("local", "空分组", emptyList()))
        assertTrue(GroupExportList.format("local", "  ", listOf(local)).startsWith("分组清单：未命名分组（共 1 项"))
        assertTrue(GroupExportList.isVaultScope("vault"))
        assertFalse(GroupExportList.isVaultScope("local"))
    }
}
