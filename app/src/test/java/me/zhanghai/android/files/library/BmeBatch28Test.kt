package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch28Test {

    // ---- 任务 1 PDF 书签备注（规范化/截断/变更判定、保险箱禁用、withNote） ----
    @Test fun pdfBookmarkNoteRules() {
        assertTrue(PdfBookmarkNote.canEdit("f:/sdcard/a.pdf"))
        assertFalse(PdfBookmarkNote.canEdit("v:node1"))
        assertTrue(PdfBookmarkNote.isVaultKey("v:x"))
        assertFalse(PdfBookmarkNote.isVaultKey("f:/x"))
        assertEquals("", PdfBookmarkNote.normalize(null))
        assertEquals("", PdfBookmarkNote.normalize("   "))
        assertEquals("hi", PdfBookmarkNote.normalize("  hi  "))
        assertEquals("a".repeat(200), PdfBookmarkNote.normalize("a".repeat(300)))
        assertTrue(PdfBookmarkNote.isClear(""))
        assertTrue(PdfBookmarkNote.isClear(null))
        assertFalse(PdfBookmarkNote.isClear("x"))
        assertFalse(PdfBookmarkNote.wouldChange("a".repeat(200), "a".repeat(300)))
        assertTrue(PdfBookmarkNote.wouldChange("a".repeat(200), "b"))
        assertFalse(PdfBookmarkNote.wouldChange(" hi ", "hi"))
        assertTrue(PdfBookmarkNote.wouldChange("hi", ""))
        assertFalse(PdfBookmarkNote.wouldChange("", "  "))
        assertEquals("", PdfBookmarkNote.summary(""))
        assertEquals("hi", PdfBookmarkNote.summary("hi"))
        assertEquals("a".repeat(40) + "\u2026", PdfBookmarkNote.summary("a".repeat(50)))
        val a = PdfBookmark(pageIndex = 5, totalPages = 10, createdAt = 2L)
        val b = PdfBookmark(pageIndex = 2, totalPages = 10, createdAt = 1L)
        val list = listOf(b, a)
        val noted = PdfBookmarks.withNote(list, a, "  公式页  ")
        assertEquals("公式页", noted[1].note)
        assertEquals(5, noted[1].pageIndex)
        assertEquals(10, noted[1].totalPages)
        assertEquals("", noted[0].note)
        assertEquals(200, PdfBookmarks.withNote(list, b, "x".repeat(300))[0].note.length)
        assertEquals("", PdfBookmarks.withNote(noted, a, "   ")[1].note)
        assertEquals(list, PdfBookmarks.withNote(list, PdfBookmark(9, 10, 9L), "x"))
        assertEquals("hi", PdfBookmarks.normalize(PdfBookmark(1, 2, 1L, "  hi  ")).note)
    }

    // ---- 任务 2 标签清单导出（本地含名、保险箱只计数汇总不含标签名、空口径） ----
    private fun entry(key: String, tags: List<String> = emptyList(), progress: MediaProgress? = null, favorite: Boolean = false): MediaEntry =
        MediaEntry(MediaItem(key = key, type = "novel", title = "t", addedAt = 1L, tags = tags, favorite = favorite), progress)

    private fun prog(key: String, value: Long, total: Long): MediaProgress =
        MediaProgress(key = key, type = "novel", title = "t", value = value, extra = null, total = total, updatedAt = 1L)

    @Test fun tagExportListRules() {
        assertEquals(false, TagExportList.isVaultScope("local"))
        assertEquals(true, TagExportList.isVaultScope("vault"))
        assertEquals("- #科幻 · 2 项", TagExportList.lineOf(TagStats.TagCount("科幻", 2)))
        // 手算口径：sanitize 把 [\r\n]+ 替换为空格再 trim，"a\nb"=>"a b"（不断行、不截断后段），故行内为 - #a b · 1 项
        assertEquals("- #a b · 1 项", TagExportList.lineOf(TagStats.TagCount("a\nb", 1)))
        val stats = listOf(
            TagStats.TagCount("科幻", 3),
            TagStats.TagCount("重读", 2),
            TagStats.TagCount("练字", 2),
            TagStats.TagCount("散文", 1)
        )
        assertEquals(listOf("- 3 项 × 1 个标签", "- 2 项 × 2 个标签", "- 1 项 × 1 个标签"), TagExportList.distributionLines(stats))
        assertEquals(emptyList<String>(), TagExportList.distributionLines(emptyList()))
        val local = TagExportList.format("local", stats)
        assertEquals("标签清单：共 4 个标签，8 项次\n- #科幻 · 3 项\n- #重读 · 2 项\n- #练字 · 2 项\n- #散文 · 1 项", local)
        val vault = TagExportList.format("vault", stats)
        assertEquals("保险箱标签清单（脱敏）：共 4 个标签，8 项次，不含标签名\n- 3 项 × 1 个标签\n- 2 项 × 2 个标签\n- 1 项 × 1 个标签", vault)
        assertFalse(vault.contains("科幻"))
        assertEquals("标签清单：共 0 个标签，0 项次\n暂无标签标注。", TagExportList.format("local", emptyList()))
        assertEquals("保险箱标签清单（脱敏）：共 0 个标签，0 项次，不含标签名\n暂无标签标注。", TagExportList.format("vault", emptyList()))
        // entries 入口按作用域隔离：本地只统计 f:、保险箱只统计 v:
        val entries = listOf(
            entry("f:/a", listOf("科幻", "重读")),
            entry("f:/b", listOf("科幻")),
            entry("v:1", listOf("科幻", "隐"))
        )
        assertEquals("标签清单：共 2 个标签，3 项次\n- #科幻 · 2 项\n- #重读 · 1 项", TagExportList.formatEntries("local", entries))
        assertEquals("保险箱标签清单（脱敏）：共 2 个标签，2 项次，不含标签名\n- 1 项 × 2 个标签", TagExportList.formatEntries("vault", entries))
    }

    // ---- 任务 3 收藏完成率统计（收藏数/已读完/完成率、空收藏、作用域隔离） ----
    @Test fun favoriteStatsRules() {
        val entries = listOf(
            entry("f:/a", favorite = true, progress = prog("f:/a", 10L, 10L)),   // 收藏+已读完
            entry("f:/b", favorite = true, progress = prog("f:/b", 5L, 10L)),     // 收藏+进行中
            entry("f:/c", favorite = true),                                       // 收藏+未开始
            entry("f:/d", progress = prog("f:/d", 10L, 10L))                      // 非收藏已读完（不计入）
        )
        val c = FavoriteStats.counts(entries)
        assertEquals(FavoriteStats.Count(3, 1), c)
        assertEquals("收藏 3 项 · 已读完 1", FavoriteStats.lineOf(c))
        assertEquals(33, FavoriteStats.percentOf(c))
        assertEquals("收藏 3 项 · 已读完 1 · 完成率 33%", FavoriteStats.summaryLine(c))
        assertEquals(FavoriteStats.Count(3, 1), FavoriteStats.scopedCounts(entries, "local"))
        assertEquals(FavoriteStats.Count(0, 0), FavoriteStats.scopedCounts(entries, "vault"))
        assertEquals(FavoriteStats.Count(3, 1), FavoriteStats.scopedCounts(entries, ""))
        // 无已读完的收藏：只显示收藏数+完成率 0%
        val none = FavoriteStats.counts(listOf(entry("f:/a", favorite = true)))
        assertEquals(FavoriteStats.Count(1, 0), none)
        assertEquals("收藏 1 项", FavoriteStats.lineOf(none))
        assertEquals(0, FavoriteStats.percentOf(none))
        assertEquals("收藏 1 项 · 完成率 0%", FavoriteStats.summaryLine(none))
        // 全部收藏已读完 100% （手动标记 readOverride=true 口径）
        val manual = MediaEntry(MediaItem(key = "f:/a", type = "novel", title = "t", addedAt = 1L, favorite = true, readOverride = true), null)
        val all = FavoriteStats.counts(listOf(manual, entry("f:/b", favorite = true, progress = prog("f:/b", 10L, 10L))))
        assertEquals(100, FavoriteStats.percentOf(all))
        assertEquals("收藏 2 项 · 已读完 2 · 完成率 100%", FavoriteStats.summaryLine(all))
        // 空收藏口径
        val empty = FavoriteStats.counts(emptyList())
        assertEquals(FavoriteStats.Count(0, 0), empty)
        assertEquals("收藏 0 项", FavoriteStats.lineOf(empty))
        assertEquals("收藏 0 项", FavoriteStats.summaryLine(empty))
        assertEquals(0, FavoriteStats.percentOf(empty))
        // 作用域隔离混排：保险箱收藏单独统计
        val mixed = entries + listOf(
            entry("v:1", favorite = true, progress = prog("v:1", 10L, 10L)),
            entry("v:2", favorite = true)
        )
        assertEquals(FavoriteStats.Count(3, 1), FavoriteStats.scopedCounts(mixed, "local"))
        assertEquals(FavoriteStats.Count(2, 1), FavoriteStats.scopedCounts(mixed, "vault"))
        assertEquals(50, FavoriteStats.percentOf(FavoriteStats.scopedCounts(mixed, "vault")))
    }
}
