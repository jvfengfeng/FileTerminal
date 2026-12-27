package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch91VaultBackupTest {

    @Test fun dirExportSucceeded() {
        // 手工核算：空目录（无子项）恒成功；全 true 成功；任一 false 失败；首/尾失败均失败
        assertTrue(VaultExportCheck.dirExportSucceeded(emptyList()))
        assertTrue(VaultExportCheck.dirExportSucceeded(listOf(true)))
        assertTrue(VaultExportCheck.dirExportSucceeded(listOf(true, true, true)))
        assertFalse(VaultExportCheck.dirExportSucceeded(listOf(true, false, true)))
        assertFalse(VaultExportCheck.dirExportSucceeded(listOf(false)))
        assertFalse(VaultExportCheck.dirExportSucceeded(listOf(true, true, false)))
    }

    @Test fun lockCleanupComplete() {
        // 手工核算：三步全真才完整；任一步缺失即不完整（对应备份导入原自创路径缺缓存代次/元数据通知两步）
        assertTrue(VaultExportCheck.lockCleanupComplete(true, true, true))
        assertFalse(VaultExportCheck.lockCleanupComplete(false, true, true))
        assertFalse(VaultExportCheck.lockCleanupComplete(true, false, true))
        assertFalse(VaultExportCheck.lockCleanupComplete(true, true, false))
        assertFalse(VaultExportCheck.lockCleanupComplete(false, false, false))
    }

    @Test fun throttleBoundariesUnchanged() {
        // 回归：节流口径未动（FREE_FAILURES=3 内 0 延迟，之后 1s/2s/4s 指数，封顶 60s）
        assertEquals(0L, UnlockThrottle.delayAfterFailure(0))
        assertEquals(0L, UnlockThrottle.delayAfterFailure(3))
        assertEquals(1000L, UnlockThrottle.delayAfterFailure(4))
        assertEquals(2000L, UnlockThrottle.delayAfterFailure(5))
        assertEquals(4000L, UnlockThrottle.delayAfterFailure(6))
        assertEquals(60000L, UnlockThrottle.delayAfterFailure(100))
        assertEquals(500L, UnlockThrottle.remainingMs(1500L, 1000L))
        assertEquals(0L, UnlockThrottle.remainingMs(1000L, 1500L))
    }

    @Test fun trashRestoreNamingAndParent() {
        // 回归：回收站恢复同名自动编号、同名冲突不覆盖；原父目录无效回根
        assertEquals("a.txt", VaultTrash.uniqueRestoreName("a.txt", setOf("b.txt")))
        assertEquals("a (1).txt", VaultTrash.uniqueRestoreName("a.txt", setOf("a.txt")))
        assertEquals("a (2).txt", VaultTrash.uniqueRestoreName("a.txt", setOf("a.txt", "a (1).txt")))
        assertEquals("p1", VaultTrash.restoreParentId("p1", true, false))
        assertEquals(null, VaultTrash.restoreParentId("p1", false, false))
        assertEquals(null, VaultTrash.restoreParentId("p1", true, true))
        assertEquals(null, VaultTrash.restoreParentId(null, true, false))
    }

    @Test fun backupManifestRoundTripAndTamper() {
        // 手工核算：1 文件 size=100，总大小=100；篡改大小后 compare 应 SIZE_MISMATCH（先于 hash）
        val sha = "a".repeat(64)
        val m = VaultBackupRules.Manifest(1, 1700000000000L, 1, 100L, listOf(VaultBackupRules.EntryInfo("vault.json", 100L, sha)))
        val json = VaultBackupRules.manifestToJson(m)
        val parsed = VaultBackupRules.parseManifest(json)
        assertEquals(1, parsed?.formatVersion)
        assertEquals(100L, parsed?.totalSizeBytes)
        assertEquals(1, parsed?.files?.size)
        assertEquals(sha, parsed?.files?.firstOrNull()?.sha256)
        val shaB = "b".repeat(64)
        val m2 = VaultBackupRules.Manifest(1, 1700000000000L, 1, 101L, listOf(VaultBackupRules.EntryInfo("vault.json", 100L, sha), VaultBackupRules.EntryInfo("index.bin", 1L, shaB)))
        val cmpOk = VaultBackupRules.compareManifest(m2.files, listOf(VaultBackupRules.ActualFile("vault.json", 100L, sha), VaultBackupRules.ActualFile("index.bin", 1L, shaB)), 101L)
        assertEquals(null, cmpOk.problem)
        val cmpExtra = VaultBackupRules.compareManifest(m2.files, listOf(VaultBackupRules.ActualFile("vault.json", 100L, sha), VaultBackupRules.ActualFile("index.bin", 1L, shaB), VaultBackupRules.ActualFile("b/x.bin", 1L, shaB)), 101L)
        assertEquals(VaultBackupRules.Problem.EXTRA_FILE, cmpExtra.problem)
        val cmpSize = VaultBackupRules.compareManifest(m2.files, listOf(VaultBackupRules.ActualFile("vault.json", 99L, sha), VaultBackupRules.ActualFile("index.bin", 1L, shaB)), 101L)
        assertEquals(VaultBackupRules.Problem.SIZE_MISMATCH, cmpSize.problem)
        assertTrue(VaultBackupRules.isSupportedFormat(m))
        assertTrue(VaultBackupRules.isSupportedHeaderVersion(1))
        assertFalse(VaultBackupRules.isSupportedHeaderVersion(2))
    }
}
