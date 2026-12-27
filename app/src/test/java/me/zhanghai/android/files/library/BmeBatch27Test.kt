package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.PdfReadingTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch27Test {

    // ---- 任务 1 PDF 预计阅读时长（每页秒数档位、剩余页数钳制、ceil 口径） ----
    @Test fun pdfReadingTimeRules() {
        assertEquals(30, PdfReadingTime.DEFAULT_SEC_PER_PAGE)
        assertEquals(1, PdfReadingTime.DEFAULT_INDEX)
        assertEquals(PdfReadingTime.DEFAULT_INDEX, PdfReadingTime.restoreIndex(99))
        assertEquals(PdfReadingTime.DEFAULT_INDEX, PdfReadingTime.restoreIndex(-1))
        assertEquals(15, PdfReadingTime.secondsPerPageOf(0))
        assertEquals(30, PdfReadingTime.secondsPerPageOf(1))
        assertEquals(45, PdfReadingTime.secondsPerPageOf(2))
        assertEquals(60, PdfReadingTime.secondsPerPageOf(3))
        assertEquals(30, PdfReadingTime.secondsPerPageOf(99))
        assertEquals("15 秒/页", PdfReadingTime.label(0))
        assertEquals("60 秒/页", PdfReadingTime.label(3))
        assertEquals("30 秒/页", PdfReadingTime.label(99))
        // 步进钳制不回绕
        assertEquals(0, PdfReadingTime.step(0, -1))
        assertEquals(3, PdfReadingTime.step(3, 1))
        assertEquals(2, PdfReadingTime.step(1, 1))
        assertEquals(0, PdfReadingTime.step(1, -5))
        assertEquals(3, PdfReadingTime.step(1, 5))
        assertEquals("reading_time_index", PdfReadingTime.PREF_KEY)
        // 剩余页数：total-current-1，越界钳制
        assertEquals(0, PdfReadingTime.remainingPages(9, 10))
        assertEquals(9, PdfReadingTime.remainingPages(0, 10))
        assertEquals(0, PdfReadingTime.remainingPages(0, 1))
        assertEquals(0, PdfReadingTime.remainingPages(5, 0))
        assertEquals(0, PdfReadingTime.remainingPages(5, -3))
        assertEquals(9, PdfReadingTime.remainingPages(-5, 10))
        assertEquals(0, PdfReadingTime.remainingPages(99, 10))
        // 剩余分钟手算：99 页×30 秒=2970 秒=49.5 -> ceil 50
        assertEquals(50L, PdfReadingTime.remainingMinutes(0, 100, 30))
        // 10 页在第 0 页：剩余 9 页×45 秒=405 秒=6.75 -> ceil 7
        assertEquals(7L, PdfReadingTime.remainingMinutes(0, 10, 45))
        // 缺省每页 30 秒：9 页×30=270 秒=4.5 -> ceil 5
        assertEquals(5L, PdfReadingTime.remainingMinutes(0, 10))
        // 末页/无页 -> 0 分钟；每页秒数钳 ≥1：9 页×1 秒 -> ceil 1 分钟
        assertEquals(0L, PdfReadingTime.remainingMinutes(9, 10, 30))
        assertEquals(0L, PdfReadingTime.remainingMinutes(0, 0, 30))
        assertEquals(1L, PdfReadingTime.remainingMinutes(0, 10, 0))
        // 文案：<60「剩余约 X 分钟」；≥60「剩余约 H 小时 [Y 分钟]」；无页数空串
        assertEquals("剩余约 50 分钟", PdfReadingTime.remainingLine(0, 100, 30))
        assertEquals("剩余约 0 分钟", PdfReadingTime.remainingLine(9, 10, 30))
        // 120 页第 0 页：剩余 119×30=3570 秒=59.5 -> ceil 60 分钟 -> 约 1 小时
        assertEquals("剩余约 1 小时", PdfReadingTime.remainingLine(0, 120, 30))
        // 121 页第 0 页：剩余 120×30=3600 秒=60 分钟整 -> 约 1 小时（同上口径校验 60 整）
        assertEquals("剩余约 1 小时", PdfReadingTime.remainingLine(0, 121, 30))
        // 123 页第 0 页：剩余 122×30=3660 秒=61 分钟 -> 约 1 小时 1 分钟
        assertEquals("剩余约 1 小时 1 分钟", PdfReadingTime.remainingLine(0, 123, 30))
        assertEquals("", PdfReadingTime.remainingLine(0, 0, 30))
    }

    // ---- 任务 2 漫画书签备注（规范化/截断/变更判定、保险箱禁用） ----
    @Test fun mangaBookmarkNoteRules() {
        assertTrue(MangaBookmarkNote.canEdit("f:/sdcard/a.zip"))
        assertFalse(MangaBookmarkNote.canEdit("v:node1"))
        assertTrue(MangaBookmarkNote.isVaultKey("v:x"))
        assertFalse(MangaBookmarkNote.isVaultKey("f:/x"))
        // 规范化复用 EntryNotes：trim + 至多 200 字
        assertEquals("", MangaBookmarkNote.normalize(null))
        assertEquals("", MangaBookmarkNote.normalize("   "))
        assertEquals("hi", MangaBookmarkNote.normalize("  hi  "))
        assertEquals("a".repeat(200), MangaBookmarkNote.normalize("a".repeat(300)))
        assertTrue(MangaBookmarkNote.isClear(""))
        assertTrue(MangaBookmarkNote.isClear(null))
        assertFalse(MangaBookmarkNote.isClear("x"))
        // 变更判定：先规范化截断再比较
        assertFalse(MangaBookmarkNote.wouldChange("a".repeat(200), "a".repeat(300)))
        assertTrue(MangaBookmarkNote.wouldChange("a".repeat(200), "b"))
        assertFalse(MangaBookmarkNote.wouldChange(" hi ", "hi"))
        assertTrue(MangaBookmarkNote.wouldChange("hi", ""))
        assertFalse(MangaBookmarkNote.wouldChange("", "  "))
        // 摘要
        assertEquals("", MangaBookmarkNote.summary(""))
        assertEquals("hi", MangaBookmarkNote.summary("hi"))
        assertEquals("a".repeat(40) + "\u2026", MangaBookmarkNote.summary("a".repeat(50)))
        // withNote：按页码设置/清除，未找到原样，顺序与页码不变
        val a = MangaBookmark(pageIndex = 5, totalPages = 10, createdAt = 2L)
        val b = MangaBookmark(pageIndex = 2, totalPages = 10, createdAt = 1L)
        val list = listOf(b, a)
        val noted = MangaBookmarks.withNote(list, a, "  高潮页  ")
        assertEquals("高潮页", noted[1].note)
        assertEquals(5, noted[1].pageIndex)
        assertEquals(10, noted[1].totalPages)
        assertEquals("", noted[0].note)
        assertEquals(200, MangaBookmarks.withNote(list, b, "x".repeat(300))[0].note.length)
        assertEquals("", MangaBookmarks.withNote(noted, a, "   ")[1].note)
        assertEquals(list, MangaBookmarks.withNote(list, MangaBookmark(9, 10, 9L), "x"))
        assertEquals("hi", MangaBookmarks.normalize(MangaBookmark(1, 2, 1L, "  hi  ")).note)
    }

    // ---- 任务 3 分组条目统计（总数/已读完、作用域隔离、文案） ----
    private fun entry(key: String, progress: MediaProgress?): MediaEntry =
        MediaEntry(MediaItem(key = key, type = "novel", title = "t", addedAt = 1L), progress)

    private fun prog(key: String, value: Long, total: Long): MediaProgress =
        MediaProgress(key = key, type = "novel", title = "t", value = value, extra = null, total = total, updatedAt = 1L)

    @Test fun groupStatsRules() {
        val entries = listOf(
            entry("f:/a", prog("f:/a", 10L, 10L)),   // 100% -> 已读完
            entry("f:/b", prog("f:/b", 5L, 10L)),     // 50% -> 进行中
            entry("f:/c", null),                      // 无进度 -> 未开始
            entry("f:/d", prog("f:/d", 0L, 10L))      // 0 进度 -> 未开始
        )
        val c = GroupStats.counts(entries)
        assertEquals(GroupStats.Count(4, 1), c)
        assertEquals("共 4 项 · 已读完 1", GroupStats.lineOf(c))
        assertEquals(25, GroupStats.percentOf(c))
        assertEquals("共 4 项 · 已读完 1 · 25%", GroupStats.summaryLine(c))
        // 手动已读完优先（readOverride=true、无进度也算已读完；false 则不算）
        val manual = listOf(
            MediaEntry(MediaItem(key = "f:/a", type = "novel", title = "t", addedAt = 1L, readOverride = true), null),
            MediaEntry(MediaItem(key = "f:/b", type = "novel", title = "t", addedAt = 1L, readOverride = false), prog("f:/b", 10L, 10L))
        )
        assertEquals(GroupStats.Count(2, 1), GroupStats.counts(manual))
        // 无已读完：只总数，不附后缀；完成率 0
        val none = GroupStats.counts(listOf(entry("f:/a", null)))
        assertEquals("共 1 项", GroupStats.lineOf(none))
        assertEquals("共 1 项 · 0%", GroupStats.summaryLine(none))
        // 空分组
        val empty = GroupStats.counts(emptyList())
        assertEquals(GroupStats.Count(0, 0), empty)
        assertEquals("共 0 项", GroupStats.lineOf(empty))
        assertEquals("共 0 项", GroupStats.summaryLine(empty))
        assertEquals(0, GroupStats.percentOf(empty))
        // 全部已读完 100%
        val all = GroupStats.counts(listOf(entry("f:/a", prog("f:/a", 10L, 10L)), entry("f:/b", prog("f:/b", 10L, 10L))))
        assertEquals(100, GroupStats.percentOf(all))
        assertEquals("共 2 项 · 已读完 2 · 100%", GroupStats.summaryLine(all))
        // 作用域隔离：本地只计 f:、保险箱只计 v:
        val mixed = entries + listOf(entry("v:1", prog("v:1", 10L, 10L)), entry("v:2", null))
        assertEquals(c, GroupStats.scopedCounts(mixed, "local"))
        assertEquals(GroupStats.Count(2, 1), GroupStats.scopedCounts(mixed, "vault"))
        assertEquals(c, GroupStats.scopedCounts(mixed, ""))
    }
}
