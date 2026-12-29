package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// 第207批：加密备份导入边界纯逻辑单测（断言手工复算）。
class BmeBatch207BackupBoundaryTest {

    @Test fun manifestEntryCountCap() {
        // 手工复算：上限 MAX_BLOBS+2 = 200002；恰上限通过、超上限判损坏（返回 null，调用方按 MANIFEST_INVALID 报错）
        val sha = "a".repeat(64)
        val atCap = VaultBackupRules.Manifest(1, 5L, 1, 200002L, List(200002) { VaultBackupRules.EntryInfo("vault.json", 1L, sha) })
        val parsedAtCap = VaultBackupRules.parseManifest(VaultBackupRules.manifestToJson(atCap))
        assertEquals(200002, parsedAtCap?.files?.size)
        assertEquals(1, parsedAtCap?.formatVersion)
        val overCap = VaultBackupRules.Manifest(1, 5L, 1, 200003L, List(200003) { VaultBackupRules.EntryInfo("vault.json", 1L, sha) })
        assertNull(VaultBackupRules.parseManifest(VaultBackupRules.manifestToJson(overCap)))
        // 正常小清单不受影响：2 文件往返一致
        val shaB = "b".repeat(64)
        val small = VaultBackupRules.Manifest(1, 1700000000000L, 1, 101L, listOf(VaultBackupRules.EntryInfo("vault.json", 100L, sha), VaultBackupRules.EntryInfo("index.bin", 1L, shaB)))
        val parsedSmall = VaultBackupRules.parseManifest(VaultBackupRules.manifestToJson(small))
        assertEquals(2, parsedSmall?.files?.size)
        assertEquals(101L, parsedSmall?.totalSizeBytes)
    }

    @Test fun restoreKeepSetExcludesOrphans() {
        // 手工复算：恢复后保留集合仅清单内条目——清单外 blob 与临时文件不在保留集（调用方据此删除）
        val sha = "c".repeat(64)
        val manifest = VaultBackupRules.Manifest(1, 5L, 1, 3L, listOf(
            VaultBackupRules.EntryInfo("vault.json", 1L, sha),
            VaultBackupRules.EntryInfo("index.bin", 1L, sha),
            VaultBackupRules.EntryInfo("b/keep.bin", 1L, sha)
        ))
        val keep = manifest.files.mapTo(HashSet()) { it.path }
        assertEquals(true, "b/keep.bin" in keep)
        assertEquals(false, "b/orphan.bin" in keep)
        assertEquals(false, "index.bin.tmp" in keep)
        // 清单总大小口径回归：3 文件各 1 字节总和为 3
        assertEquals(3L, VaultBackupRules.totalSize(manifest.files))
    }

    @Test fun fsyncExportRegression() {
        // 回归锁：导出落盘口径为 flush 后 sync 再校验长度（生产代码对账，本处只锁纯逻辑侧：长度不一致判失败）
        assertEquals(VaultIntegrity.FileOutcome.Ok, VaultIntegrity.sizeOutcome(100L, 100L))
        assertEquals(VaultIntegrity.FileOutcome.SizeMismatch(99L, 100L), VaultIntegrity.sizeOutcome(99L, 100L))
    }
}
