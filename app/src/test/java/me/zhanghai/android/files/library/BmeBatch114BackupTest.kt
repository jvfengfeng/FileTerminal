package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBackupRules
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric：malformedGroupRejectedWholeParse 经 LibraryBackupJson 使用 org.json，纯 JVM 下为空桩（put 抛 Stub RuntimeException），与 LibraryBackupAndBookmarksTest 同口径。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch114BackupTest {

    private fun item(key: String, title: String) = MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = 1L)
    private fun prog(key: String, value: Long) = MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = "t", value = value, extra = null, updatedAt = 1L)

    @Test fun orphanProgressDroppedOnMerge() {
        val cur = LibraryBackupData(listOf(item("f:/a.txt", "A")), emptyList(), listOf(prog("f:/a.txt", 1), prog("f:/gone.txt", 9)))
        val m = LibraryBackupMerge.merge(cur, LibraryBackupData(emptyList(), emptyList(), emptyList()))
        assertEquals(1, m.items.size)
        assertEquals(1, m.progresses.size)
        assertEquals("f:/a.txt", m.progresses[0].key)
    }

    @Test fun groupFieldGates() {
        assertTrue(LibraryBackupMerge.isValidGroupFields("g1", "manga"))
        assertFalse(LibraryBackupMerge.isValidGroupFields("", "manga"))
        assertFalse(LibraryBackupMerge.isValidGroupFields("g1", "  "))
        assertEquals("vault", LibraryBackupMerge.normalizeScope("vault"))
        assertEquals("local", LibraryBackupMerge.normalizeScope("bogus"))
        assertEquals("local", LibraryBackupMerge.normalizeScope(null))
    }

    @Test fun malformedGroupRejectedWholeParse() {
        val bad = JSONObject().put("app", "FileTerminal").put("backupVersion", 1).put("items", org.json.JSONArray()).put("groups", org.json.JSONArray().put(JSONObject().put("type", "manga"))).toString()
        try { LibraryBackupJson.parse(bad); fail("expected rejection") } catch (e: IllegalArgumentException) { assertEquals("备份分组缺少 id/type（第 1 组）", e.message) }
    }

    @Test fun unpackCapTightened() {
        // min(declared, streamed) - written; inflated declared cannot loosen beyond streamed
        assertEquals(40L, VaultBackupRules.unpackCap(100L, 40L, 0L))
        assertEquals(30L, VaultBackupRules.unpackCap(100L, 40L, 10L))
        assertEquals(-5L, VaultBackupRules.unpackCap(100L, 40L, 45L))
        assertEquals(0L, VaultBackupRules.unpackCap(-1L, -2L, 0L))
    }
}
