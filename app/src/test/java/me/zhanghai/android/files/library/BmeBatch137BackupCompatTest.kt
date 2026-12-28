package me.zhanghai.android.files.library

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric：经 LibraryBackupJson 使用 android org.json（与 LibraryBackupAndBookmarksTest 同口径）。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch137BackupCompatTest {

    private fun item(key: String, title: String, spent: Long = 0L, added: Long = 1L) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = added, spentMs = spent)

    private fun prog(key: String, v: Long, updated: Long) =
        MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", value = v, extra = null, updatedAt = updated, total = 10L)

    private fun expectReject(json: String, needle: String) {
        try { LibraryBackupJson.parse(json); fail("expected rejection: " + needle) }
        catch (err: IllegalArgumentException) { assertTrue("msg=" + err.message, err.message!!.contains(needle)) }
    }

    @Test fun typeErrorFieldsRejectedWholeFile() {
        expectReject(JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("rating", "x"))).toString(), "rating")
        expectReject(JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("read", 123))).toString(), "read")
        expectReject(JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("favorite", "yes"))).toString(), "favorite")
        expectReject(JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("spentMs", "abc"))).toString(), "spentMs")
        val ok = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("rating", 9).put("read", true).put("spentMs", 500L).put("favorite", true))).toString()
        val parsed = LibraryBackupJson.parse(ok)
        assertEquals(5, parsed.items[0].rating)
        assertEquals(true, parsed.items[0].readOverride)
        assertEquals(500L, parsed.items[0].spentMs)
        assertTrue(parsed.items[0].favorite)
    }

    @Test fun missingFieldsToleratedUnknownFieldsIgnored() {
        val legacy = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/old.txt").put("type", "novel"))).toString()
        val p1 = LibraryBackupJson.parse(legacy)
        assertEquals(1, p1.items.size)
        assertEquals(false, p1.items[0].favorite)
        assertEquals(null, p1.items[0].readOverride)
        assertEquals(0, p1.items[0].rating)
        val future = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("unknownRootField", JSONObject().put("x", 1))
            .put("items", JSONArray().put(JSONObject().put("key", "f:/new.txt").put("type", "novel").put("futureField", "y"))).toString()
        val p2 = LibraryBackupJson.parse(future)
        assertEquals(1, p2.items.size)
        assertEquals("f:/new.txt", p2.items[0].key)
        val empty = JSONObject().put("app", "FileTerminal").put("backupVersion", 1).put("items", JSONArray()).toString()
        val p3 = LibraryBackupJson.parse(empty)
        assertTrue(p3.items.isEmpty() && p3.groups.isEmpty() && p3.progresses.isEmpty())
        expectReject(" ".repeat(LibraryBackupMerge.MAX_BACKUP_CHARS + 1), "过大")
    }

    @Test fun duplicateKeysDedupedBeforeMerge() {
        val cur = LibraryBackupData(listOf(item("f:/a.txt", "cur", spent = 10L, added = 1L)), emptyList(), listOf(prog("f:/a.txt", 1L, 100L)))
        val inc = LibraryBackupData(
            items = listOf(item("f:/a.txt", "first", spent = 50L, added = 5L), item("f:/a.txt", "second", spent = 20L, added = 9L)),
            groups = emptyList(),
            progresses = listOf(prog("f:/a.txt", 7L, 50L), prog("f:/a.txt", 8L, 150L))
        )
        val m = LibraryBackupMerge.merge(cur, inc)
        assertEquals(0, m.result.itemsAdded)
        assertEquals(1, m.result.itemsUpdated)
        val merged = m.items.first { it.key == "f:/a.txt" }
        assertEquals("first", merged.title)
        assertEquals(50L, merged.spentMs)
        assertEquals(9L, merged.addedAt)
        assertEquals(1, m.progresses.size)
        assertEquals(8L, m.progresses[0].value)
        assertEquals(1, m.result.progressesUpdated)
        val cur2 = LibraryBackupData(emptyList(), emptyList(), emptyList())
        val m2 = LibraryBackupMerge.merge(cur2, inc)
        assertEquals(1, m2.result.itemsAdded)
        assertEquals(0, m2.result.itemsUpdated)
    }
}
