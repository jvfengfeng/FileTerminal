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

// Robolectric：经 LibraryBackupJson 使用 android org.json（与第137批同口径）。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch169BackupImportTest {

    private fun item(key: String, title: String, spent: Long = 0L, added: Long = 1L) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = added, spentMs = spent)

    private fun prog(key: String, v: Long, updated: Long) =
        MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", value = v, extra = null, updatedAt = updated, total = 10L)

    private fun expectReject(json: String, needle: String) {
        try { LibraryBackupJson.parse(json); fail("expected rejection: " + needle) }
        catch (err: IllegalArgumentException) { assertTrue("msg=" + err.message, err.message!!.contains(needle)) }
    }

    @Test fun previewSummaryManual() {
        val cur = LibraryBackupData(listOf(item("f:/a.txt", "cur", spent = 10L), item("f:/old.txt", "old")), emptyList(), listOf(prog("f:/a.txt", 1L, 100L)))
        val inc = LibraryBackupData(
            items = listOf(item("f:/a.txt", "new", spent = 5L), item("f:/b.txt", "b"), item("v:n1", ""), item("v:n2", "")),
            groups = emptyList(),
            progresses = listOf(prog("f:/a.txt", 9L, 200L), prog("f:/orphan.txt", 1L, 1L))
        )
        val s = BackupImportPreview.summarize(cur, inc)
        assertEquals(3, s.itemsAdded)
        assertEquals(1, s.itemsUpdated)
        assertEquals(1, s.progressesUpdated)
        assertEquals(0, s.groupsAdded)
        assertEquals(4, s.totalItems)
        assertEquals(2, BackupImportPreview.vaultItemCount(inc.items))
        assertTrue(BackupImportPreview.confirmText(s, 2).contains("新增 3 项"))
    }

    @Test fun progressNumAndGroupCreatedAtStrict() {
        val badValue = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel")))
            .put("progress", JSONObject().put("f:/a.txt", JSONObject().put("type", "novel").put("value", "x"))).toString()
        expectReject(badValue, "value")
        val badCreated = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray())
            .put("groups", JSONArray().put(JSONObject().put("id", "g1").put("type", "novel").put("createdAt", "x"))).toString()
        expectReject(badCreated, "createdAt")
        val badSize = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/a.txt").put("type", "novel").put("sizeBytes", "5"))).toString()
        expectReject(badSize, "sizeBytes")
    }

    @Test fun coverNameAndSizeRoundTrip() {
        val src = LibraryBackupData(
            listOf(MediaItem(key = "f:/a.txt", type = MediaLibrary.TYPE_NOVEL, title = "A", addedAt = 1L, customCover = "cover_f__a_txt.jpg", sizeBytes = 2048L, lastOpenedAt = 777L)),
            emptyList(), emptyList(), emptyMap()
        )
        val parsed = LibraryBackupJson.parse(LibraryBackupJson.toJson(src, 1L))
        assertEquals("cover_f__a_txt.jpg", parsed.items[0].customCover)
        assertEquals(2048L, parsed.items[0].sizeBytes)
        assertEquals(777L, parsed.items[0].lastOpenedAt)
        val evil = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "f:/b.txt").put("type", "novel").put("customCover", "../evil.jpg"))).toString()
        assertEquals(null, LibraryBackupJson.parse(evil).items[0].customCover)
    }

    @Test fun normalizeCoverNameManual() {
        assertEquals("cover_x.jpg", EntryNotes.normalizeCoverName(" cover_x.jpg "))
        assertEquals(null, EntryNotes.normalizeCoverName("a/b.jpg"))
        assertEquals(null, EntryNotes.normalizeCoverName(".."))
        assertEquals(null, EntryNotes.normalizeCoverName(""))
        assertEquals(null, EntryNotes.normalizeCoverName(null))
    }
}
