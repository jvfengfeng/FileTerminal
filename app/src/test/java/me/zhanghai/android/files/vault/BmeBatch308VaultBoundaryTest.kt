package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第308批：手工复算恢复编号255字节上限、逐文件密文逐块口径与回收站不冲突原样口径
class BmeBatch308VaultBoundaryTest {

    @Test fun restoreRenamingCapsAt255Bytes() {
        // 手工核算：原名 x乘250 加 txt扩展，共254字节；编号后缀 ' (1).txt' 8字节，budget=247，base截247后总255字节
        val desired = "x".repeat(250) + ".txt"
        val got = VaultTrash.uniqueRestoreName(desired, listOf(desired))
        assertEquals("x".repeat(247) + " (1).txt", got)
        assertEquals(255, got.toByteArray(Charsets.UTF_8).size)
    }

    @Test fun restoreRenamingUnchangedWhenFree() {
        // 手工核算：无冲突原样返回（含短名与超长原名不强行截断，与 VaultIndex 既有口径一致）
        assertEquals("a.txt", VaultTrash.uniqueRestoreName("a.txt", listOf("b.txt")))
        val longName = "y".repeat(250) + ".txt"
        assertEquals(longName, VaultTrash.uniqueRestoreName(longName, listOf("b.txt")))
    }

    @Test fun encryptedTotalSumsPerFile() {
        // 手工核算：chunk=1048576；每1字节文件密文=1+28=29，三文件逐文件=87（旧总口径仅31漏56）
        assertEquals(87L, VaultImportCheck.encryptedTotalBytes(listOf(1L, 1L, 1L), 1048576))
        // 手工核算：整块文件 1048576+28=1048604；1字节文件29；合计1048633
        assertEquals(1048633L, VaultImportCheck.encryptedTotalBytes(listOf(1048576L, 1L), 1048576))
        assertEquals(0L, VaultImportCheck.encryptedTotalBytes(emptyList(), 1048576))
        assertEquals(0L, VaultImportCheck.encryptedTotalBytes(listOf(0L, -5L), 1048576))
        assertTrue(VaultImportCheck.isSpaceInsufficient(29L, 28L))
    }

    @Test fun expiredBoundaryUnchanged() {
        // 手工核算：30天整恰过期、差1ms未过期（第62批口径逐值不变，仅对账）
        val t0 = 10000000L
        val retention = 30L * 24L * 60L * 60L * 1000L
        assertEquals(true, VaultTrash.isExpired(t0, t0 + retention))
        assertEquals(false, VaultTrash.isExpired(t0, t0 + retention - 1L))
    }
}
