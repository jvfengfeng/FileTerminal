package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBackupRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch256BackupDedupTest {

    @Test fun vaultImportConfirmBodyDropsValidationPrefix() {
        val body = VaultBackupRules.importConfirmBodyText()
        assertEquals("导入将覆盖当前保险箱：现有保险箱数据会先自动另存为回滚副本，导入失败会自动恢复。成功后请使用该备份对应的暗码解锁。", body)
        assertTrue(body.startsWith("导入将覆盖"))
        assertTrue(!body.contains("校验通过"))
    }

    @Test fun vaultImportSuccessTipKeepsRollbackNameOnly() {
        assertEquals("备份导入成功。请使用备份对应的暗码解锁保险箱。", VaultBackupRules.importSuccessTipText(null))
        assertEquals("备份导入成功。请使用备份对应的暗码解锁保险箱。", VaultBackupRules.importSuccessTipText("  "))
        assertEquals("备份导入成功。请使用备份对应的暗码解锁保险箱。\n原保险箱回滚副本保留在应用私有目录：rollback-1，确认无误后可在保险箱内删除。", VaultBackupRules.importSuccessTipText(" rollback-1 "))
    }

    @Test fun backupProgressNameTruncatesLongPath() {
        assertEquals("b/ab12.bin", LoadFeedback.backupProgressNameText("b/ab12.bin"))
        assertEquals("", LoadFeedback.backupProgressNameText(null))
        assertEquals("", LoadFeedback.backupProgressNameText("  "))
        val longName = "b/" + "a".repeat(30) + ".bin"
        val shown = LoadFeedback.backupProgressNameText(longName)
        assertEquals(28, shown.length)
        assertTrue(shown.endsWith("\u2026"))
        assertTrue(shown.startsWith("b/"))
        val exact = "b/" + "a".repeat(22) + ".bin"
        assertEquals(exact, LoadFeedback.backupProgressNameText(exact))
    }

    @Test fun libraryConfirmTextKeepsVaultCountSeparate() {
        val summary = BackupImportPreview.Summary(
            itemsAdded = 2, itemsUpdated = 1, progressesUpdated = 3, groupsAdded = 1,
            totalItems = 5, totalGroups = 2, totalProgresses = 4
        )
        val noVault = BackupImportPreview.confirmText(summary, 0)
        assertTrue(!noVault.contains("保险箱条目"))
        val withVault = BackupImportPreview.confirmText(summary, 2)
        assertTrue(withVault.contains("其中保险箱条目 2 项"))
    }
}
