package me.zhanghai.android.files.library

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric：本类经 LibraryBackupJson 使用 android org.json，纯 JVM 下 org.json 为空桩（put/optString 抛 Stub RuntimeException）。
// 与 MediaLibraryCompatTest 一致用 Robolectric 提供真实实现，无需新增 org.json testImplementation 依赖。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryBackupAndBookmarksTest {
    private fun item(key: String, title: String, rating: Int = 0, spent: Long = 0, added: Long = 1) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = added, rating = rating, spentMs = spent)
    private fun prog(key: String, v: Long, updated: Long) = MediaProgress(key, MediaLibrary.TYPE_NOVEL, "t", v, null, updated, 10)

    @Test fun backupJsonRoundTripAndVaultTitleStrip() {
        val data = LibraryBackupData(listOf(item("f:/a.txt", "本地", rating = 5), item("v:n1", "秘密标题")), emptyList(), listOf(prog("v:n1", 3, 100), prog("f:/a.txt", 2, 50)), mapOf("v:n1" to "秘密标题", "f:/a.txt" to "本地"))
        val json = LibraryBackupJson.toJson(data, 123L)
        assertFalse("保险箱明文标题不得导出", json.contains("秘密标题"))
        assertFalse("保险箱密文标题也不得导出", json.contains("titleEnc"))
        val parsed = LibraryBackupJson.parse(json)
        assertEquals(2, parsed.items.size)
        assertEquals(5, parsed.items.first { it.key == "f:/a.txt" }.rating)
        assertEquals("保险箱文件", parsed.items.first { it.key == "v:n1" }.title)
    }

    @Test fun backupParseRejectsBadFiles() {
        try { LibraryBackupJson.parse("{not json"); fail() } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("JSON")) }
        try { LibraryBackupJson.parse(JSONObject().put("backupVersion", 99).toString()); fail() } catch (e: IllegalArgumentException) { }
    }

    @Test fun mergeKeepsNewerProgressAndMaxSpent() {
        val cur = LibraryBackupData(listOf(item("f:/a.txt", "旧", spent = 999)), emptyList(), listOf(prog("f:/a.txt", 1, 100)))
        val inc = LibraryBackupData(listOf(item("f:/a.txt", "新", spent = 10), item("f:/b.txt", "B")), emptyList(), listOf(prog("f:/a.txt", 9, 50), prog("f:/b.txt", 1, 1)))
        val m = LibraryBackupMerge.merge(cur, inc)
        assertEquals(1, m.result.itemsAdded); assertEquals(1, m.result.itemsUpdated)
        assertEquals(999L, m.items.first { it.key == "f:/a.txt" }.spentMs)
        assertEquals("新", m.items.first { it.key == "f:/a.txt" }.title)
        assertEquals(1L, m.progresses.first { it.key == "f:/a.txt" }.value) // 较旧进度不覆盖
        assertEquals(1L, m.progresses.first { it.key == "f:/b.txt" }.value)
    }

    @Test fun ratingSortAndFilter() {
        val e = MediaLibraryQuery.entries(listOf(item("f:/1", "a", rating = 3, added = 1), item("f:/2", "b", rating = 5, added = 2), item("f:/3", "c", rating = 4, added = 3)), emptyList())
        assertEquals(listOf("f:/2", "f:/3", "f:/1"), MediaLibraryQuery.sort(e, MediaSortOrder.RATING_DESC).map { it.item.key })
        assertEquals(listOf("f:/2", "f:/3"), MediaLibraryQuery.filterByMinRating(e, 4).map { it.item.key })
        assertEquals(3, MediaLibraryQuery.filterByMinRating(e, 0).size)
    }

    @Test fun bookmarksDedupeByPosition() {
        val b1 = NovelBookmark(2, 0.5f, 10, 100, "摘录一")
        val b2 = NovelBookmark(2, 0.9f, 10, 200, "另一摘录")
        var list = NovelBookmarks.add(emptyList(), b1)
        assertTrue(NovelBookmarks.contains(list, b2))
        list = NovelBookmarks.add(list, b2)
        assertEquals(1, list.size)
        list = NovelBookmarks.add(list, NovelBookmark(3, 0.1f, 0, 300, "  多\n空白  摘录 "))
        assertEquals(2, list.size)
        assertEquals("多 空白 摘录", list[1].excerpt)
        assertEquals(1, NovelBookmarks.remove(list, b1).size)
    }
}
