package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch2Test {

    // ---- 任务1 PDF 书签纯逻辑 ----
    @Test fun pdfBookmarksDedupeSortAndRemove() {
        var list = PdfBookmarks.add(emptyList(), PdfBookmark(7, 40, 700))
        list = PdfBookmarks.add(list, PdfBookmark(3, 40, 300))
        list = PdfBookmarks.add(list, PdfBookmark(7, 99, 900)) // 同页去重，保留首次
        assertEquals(2, list.size)
        assertEquals(listOf(3, 7), list.map { it.pageIndex })
        assertEquals(40, list[1].totalPages)
        assertTrue(PdfBookmarks.contains(list, PdfBookmark(3, 0, 0)))
        assertFalse(PdfBookmarks.contains(list, PdfBookmark(4, 0, 0)))
        list = PdfBookmarks.remove(list, PdfBookmark(3, 0, 0))
        assertEquals(listOf(7), list.map { it.pageIndex })
    }

    @Test fun pdfBookmarksNormalizeAndCap() {
        val n = PdfBookmarks.normalize(PdfBookmark(-2, -1, 5))
        assertEquals(0, n.pageIndex); assertEquals(0, n.totalPages)
        var list: List<PdfBookmark> = emptyList()
        for (i in 0 until 205) list = PdfBookmarks.add(list, PdfBookmark(i, 300, i.toLong()))
        assertEquals(PdfBookmarks.MAX_BOOKMARKS, list.size)
        assertEquals(5, list.first().pageIndex)
        assertEquals(204, list.last().pageIndex) // 共添加 0..204 页，截断后保留最大的 200 条（5..204）
    }

    // ---- 任务2 条目备注纯逻辑 ----
    @Test fun entryNotesNormalizeTrimsAndCaps() {
        assertEquals("", EntryNotes.normalize(null))
        assertEquals("", EntryNotes.normalize("   "))
        assertEquals("你好", EntryNotes.normalize("  你好  "))
        assertEquals(EntryNotes.MAX_NOTE_CHARS, EntryNotes.normalize("x".repeat(250)).length)
    }

    @Test fun entryNotesSummaryTruncates() {
        assertEquals("短备注", EntryNotes.summary("  短备注  "))
        val s = EntryNotes.summary("a".repeat(100))
        assertEquals(EntryNotes.SUMMARY_CHARS + 1, s.length) // 40 字 + 省略号
        assertTrue(s.endsWith("…"))
        assertEquals("", EntryNotes.summary(""))
        assertEquals("abc…", EntryNotes.summary("abcdefgh", limit = 3))
    }

    // ---- 任务3 漫画按条目偏好纯逻辑 ----
    @Test fun mangaItemPrefsResolvePrefersStored() {
        val global = MangaItemPrefs(mode = 0, rtl = false, fitWidth = false)
        val stored = MangaItemPrefs(mode = 2, rtl = true, fitWidth = true)
        assertEquals(stored, MangaItemPrefsLogic.resolve(stored, global))
        assertEquals(global, MangaItemPrefsLogic.resolve(null, global))
    }

    @Test fun mangaItemPrefsNormalizeClampsMode() {
        assertEquals(0, MangaItemPrefsLogic.normalize(MangaItemPrefs(mode = -1)).mode)
        assertEquals(2, MangaItemPrefsLogic.normalize(MangaItemPrefs(mode = 99)).mode)
        assertEquals(storedNorm(), MangaItemPrefsLogic.normalize(MangaItemPrefs(mode = 1, rtl = true, fitWidth = true)))
    }
    private fun storedNorm() = MangaItemPrefs(mode = 1, rtl = true, fitWidth = true)

    // ---- 备份：本地备注导出/导入，保险箱备注不导出且导入置空 ----
    @Test fun backupKeepsLocalNoteDropsVaultNote() {
        val data = LibraryBackupData(
            items = listOf(
                MediaItem(key = "f:/a.txt", type = MediaLibrary.TYPE_NOVEL, title = "本地", addedAt = 1, note = "本地备注"),
                MediaItem(key = "v:n1", type = MediaLibrary.TYPE_MANGA, title = "保险箱文件", addedAt = 1, note = "不应出现")
            ),
            groups = emptyList(),
            progresses = emptyList()
        )
        val json = LibraryBackupJson.toJson(data, 123L)
        assertTrue(json.contains("本地备注"))
        assertFalse(json.contains("不应出现"))
        val parsed = LibraryBackupJson.parse(json)
        assertEquals("本地备注", parsed.items.first { it.key == "f:/a.txt" }.note)
        assertEquals("", parsed.items.first { it.key == "v:n1" }.note)
    }
}
