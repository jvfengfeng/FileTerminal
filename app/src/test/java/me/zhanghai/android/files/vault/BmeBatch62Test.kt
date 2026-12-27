package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch62Test {

    private val day = 24L * 60 * 60 * 1000L

    @Test fun exactlyThirtyDays() {
        val t0 = 1_700_000_000_000L
        // 恰好满 30 天：过期，剩余 0
        assertTrue(VaultTrash.isExpired(t0, t0 + VaultTrash.RETENTION_MS))
        assertEquals(0, VaultTrash.remainingDays(t0, t0 + VaultTrash.RETENTION_MS))
        // 差 1ms 未满 30 天：未过期，剩余向上取整为 1 天
        assertFalse(VaultTrash.isExpired(t0, t0 + VaultTrash.RETENTION_MS - 1))
        assertEquals(1, VaultTrash.remainingDays(t0, t0 + VaultTrash.RETENTION_MS - 1))
        // 刚删除
        assertFalse(VaultTrash.isExpired(t0, t0))
        assertEquals(30, VaultTrash.remainingDays(t0, t0))
        assertEquals(29, VaultTrash.remainingDays(t0, t0 + day))
        assertEquals("剩余 1 天", VaultTrash.remainingText(t0, t0 + VaultTrash.RETENTION_MS - day + 1))
    }

    @Test fun clockRollback() {
        val t0 = 1_700_000_000_000L
        // 时钟回拨到删除之前：不算过期，剩余钳制为 30
        assertFalse(VaultTrash.isExpired(t0, t0 - day))
        assertEquals(30, VaultTrash.remainingDays(t0, t0 - day))
        // 无删除时间（旧索引 0）
        assertFalse(VaultTrash.isExpired(0L, t0))
        assertEquals(30, VaultTrash.remainingDays(0L, t0))
    }

    @Test fun restoreParentAndNaming() {
        // 原父存在且未进回收站 -> 回原处；不存在或已进回收站 -> 根
        assertEquals("p1", VaultTrash.restoreParentId("p1", true, false))
        assertEquals(null, VaultTrash.restoreParentId("p1", false, false))
        assertEquals(null, VaultTrash.restoreParentId("p1", true, true))
        assertEquals(null, VaultTrash.restoreParentId(null, true, false))
        assertEquals(null, VaultTrash.restoreParentId(null, false, false))

        assertEquals("a.txt", VaultTrash.uniqueRestoreName("a.txt", listOf("b.txt")))
        assertEquals("a (1).txt", VaultTrash.uniqueRestoreName("a.txt", listOf("a.txt")))
        assertEquals("a (2).txt", VaultTrash.uniqueRestoreName("a.txt", listOf("a.txt", "a (1).txt")))
        assertEquals("folder (1)", VaultTrash.uniqueRestoreName("folder", listOf("folder")))
        assertEquals(".hidden (1)", VaultTrash.uniqueRestoreName(".hidden", listOf(".hidden")))
        assertEquals(".hidden (2)", VaultTrash.uniqueRestoreName(".hidden", listOf(".hidden", ".hidden (1)")))
    }

    @Test fun subtreeStatsCounting() {
        fun dir(id: String, parent: String?) = VaultNode(id, parent, id, true, 0L, 0L, null)
        fun file(id: String, parent: String?, size: Long) = VaultNode(id, parent, id, false, size, 0L, null)
        val nodes = listOf(
            dir("root", VaultTrash.TRASH_ROOT_ID),
            file("f1", "root", 100L),
            dir("sub", "root"),
            file("f2", "sub", 250L),
            file("f3", "sub", 50L),
            file("outside", null, 999L)
        )
        val st = VaultTrash.subtreeStats(nodes, "root")
        assertEquals(3, st.files)
        assertEquals(2, st.folders)
        assertEquals(400L, st.bytes)
        val empty = VaultTrash.subtreeStats(nodes, "missing")
        assertEquals(0, empty.files)
        assertEquals(0L, empty.bytes)
    }

    @Test fun trashTopLevelOnly() {
        val top = VaultNode("t", VaultTrash.TRASH_ROOT_ID, "t", false, 1L, 0L, null, trashedAt = 100L)
        val child = VaultNode("c", "t", "c", false, 1L, 0L, null)
        assertTrue(VaultTrash.isTrashTopLevel(top))
        assertFalse(VaultTrash.isTrashTopLevel(child))
        assertEquals(30, VaultTrash.RETENTION_DAYS)
    }
}
