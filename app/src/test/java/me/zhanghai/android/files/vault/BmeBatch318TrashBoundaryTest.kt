package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.TrashRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch318TrashBoundaryTest {

    private val now = 1000000000000L
    private val dayMs = 24L * 60L * 60L * 1000L

    @Test fun vaultUnknownTimeCountsExpiredAlignedWithLocal() {
        assertTrue(VaultTrash.isExpired(0L, now))
        assertTrue(VaultTrash.isExpired(-5L, now))
        assertTrue(TrashRules.isExpired(0L, now))
        assertFalse(VaultTrash.isExpired(now + dayMs, now))
        assertFalse(VaultTrash.isExpired(now - dayMs, now))
        assertTrue(VaultTrash.isExpired(now - 30L * dayMs, now))
    }

    @Test fun vaultExpiredIdsIncludesUnknownTime() {
        val entries = listOf(
            VaultTrashReminder.Entry("a", 10L, false, 0L),
            VaultTrashReminder.Entry("b", 10L, false, now - dayMs),
            VaultTrashReminder.Entry("c", 10L, false, now - 31L * dayMs)
        )
        assertEquals(listOf("a", "c"), VaultTrashReminder.expiredIds(entries, now))
    }

    @Test fun subtreeBytesSaturate() {
        fun node(id: String, parent: String, isDir: Boolean, size: Long) =
            VaultNode(id, parent, id, isDir, size, 0L, null)
        val nodes = listOf(
            node("root", VaultTrash.TRASH_ROOT_ID, true, 0L),
            node("f1", "root", false, Long.MAX_VALUE),
            node("f2", "root", false, 100L),
            node("f3", "root", false, -9L)
        )
        val stats = VaultTrash.subtreeStats(nodes, "root")
        assertEquals(Long.MAX_VALUE, stats.bytes)
        assertEquals(3, stats.files)
        assertEquals(1, stats.folders)
    }

    @Test fun restoreNamingCaseInsensitive() {
        assertEquals("a (1).txt", TrashRules.restoreTargetName("a.txt", setOf("A.TXT")))
        assertEquals("a.txt", TrashRules.restoreTargetName("a.txt", setOf("b.txt")))
        assertEquals("a (2).txt", TrashRules.restoreTargetName("a.txt", setOf("A.TXT", "a (1).TXT")))
        assertEquals("a.txt", TrashRules.restoreTargetName("a.txt", emptySet()))
    }

    @Test fun vaultRestoreNamingStillExactSetPath() {
        assertEquals("a.txt", VaultTrash.uniqueRestoreName("a.txt", listOf("b.txt")))
        assertEquals("a (1).txt", VaultTrash.uniqueRestoreName("a.txt", listOf("a.txt")))
    }
}
