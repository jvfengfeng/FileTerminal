package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第544批：保险箱备份恢复界面纯逻辑（手工核算）。
// 1) importConfirmBodyContentDescription544：256 主体 + 437 时间行 + 508 大小行同源整句，守卫沿用。
// 2) backupBusyContentDescription544：忙碌行 trim 整句，空回空串。
// 既有口径回归：256 正文/成功提示、341 失败 120 字钳制与导出忙碌 38 字、437 尾行守卫与三任务取消、508 成功句与危险判定。
class BmeBatch544BackupRestoreUiTest {

    private val files544 = listOf(
        VaultBackupRules.EntryInfo("vault.json", 100L, "a".repeat(64)),
        VaultBackupRules.EntryInfo("index.bin", 200L, "b".repeat(64)),
        VaultBackupRules.EntryInfo("b/id1.bin", 1024L, "c".repeat(64)),
        VaultBackupRules.EntryInfo("b/id2.bin", 512L, "d".repeat(64))
    )

    @Test fun importConfirmBodyContentDescription544() {
        val expected544 = VaultBackupRules.importConfirmBodyText() +
            VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 4) +
            VaultBackupRules.importConfirmSizeLine508(files544)
        assertEquals(expected544, VaultBackupRules.importConfirmBodyContentDescription544("2026-01-01 12:00", 4, files544))
        assertEquals(
            VaultBackupRules.importConfirmBodyText() + "\n\n备份导出时间：2026-01-01 12:00，含 4 个文件。\n密文条目 2 个，内容总大小 1.8 KB。",
            VaultBackupRules.importConfirmBodyContentDescription544("2026-01-01 12:00", 4, files544)
        )
        assertEquals(
            VaultBackupRules.importConfirmBodyText() + "\n密文条目 2 个，内容总大小 1.8 KB。",
            VaultBackupRules.importConfirmBodyContentDescription544("", 4, files544)
        )
        assertEquals(VaultBackupRules.importConfirmBodyText(), VaultBackupRules.importConfirmBodyContentDescription544("2026-01-01 12:00", 0, files544))
        assertEquals(VaultBackupRules.importConfirmBodyText(), VaultBackupRules.importConfirmBodyContentDescription544("", 0, null))
        assertEquals(VaultBackupRules.importConfirmBodyText(), VaultBackupRules.importConfirmBodyContentDescription544(null, -3, emptyList()))
        assertEquals(57, VaultBackupRules.importConfirmBodyText().length)
    }

    @Test fun backupBusyContentDescription544() {
        assertEquals("正在导出加密备份…", VaultBackupRules.backupBusyContentDescription544("正在导出加密备份…"))
        assertEquals("正在导出加密备份… b/abc.bin", VaultBackupRules.backupBusyContentDescription544("  正在导出加密备份… b/abc.bin  "))
        assertEquals("已导出 3/10 项 · a.txt", VaultBackupRules.backupBusyContentDescription544("已导出 3/10 项 · a.txt"))
        assertEquals("", VaultBackupRules.backupBusyContentDescription544(null))
        assertEquals("", VaultBackupRules.backupBusyContentDescription544(""))
        assertEquals("", VaultBackupRules.backupBusyContentDescription544("   "))
        assertEquals(
            LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin"),
            VaultBackupRules.backupBusyContentDescription544(LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin"))
        )
    }

    @Test fun regression256_341_437_508() {
        assertEquals(57, VaultBackupRules.importConfirmBodyText().length)
        assertEquals(23, VaultBackupRules.importSuccessTipText(null).length)
        assertEquals(75, VaultBackupRules.importSuccessTipText("vault.rollback.123").length)
        assertEquals("备份导入成功。请使用备份对应的暗码解锁保险箱。", VaultBackupRules.importSuccessTipText(null))
        assertEquals(120, VaultBackupRules.displayFailure341("X".repeat(130)).length)
        assertEquals(38, LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin").length)
        assertEquals("正在导出加密备份…", LoadFeedback.backupProgressText341(null))
        assertEquals("正在导出加密备份… b/ab.bin", LoadFeedback.backupProgressText341("b/ab.bin"))
        assertEquals("", VaultBackupRules.importConfirmFooter437("", 42))
        assertEquals("", VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 0))
        assertEquals("已取消导出备份", VaultBackupRules.backupCancelledText437("export"))
        assertEquals("已取消导入，已恢复原保险箱", VaultBackupRules.backupCancelledText437("import"))
        assertEquals("已取消校验备份", VaultBackupRules.backupCancelledText437("validate"))
        assertEquals(71, VaultBackupRules.exportSuccessText437("FileTerminal-vault-backup-20260101-120000.zip").length)
        assertEquals(
            "备份已导出到 Download/FileTerminal-vault-backup-20260101-120000.zip（2 个文件，1.5 KB），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508("FileTerminal-vault-backup-20260101-120000.zip", 2, 1536L)
        )
        assertEquals("\n密文条目 2 个，内容总大小 1.8 KB。", VaultBackupRules.importConfirmSizeLine508(files544))
        assertTrue(VaultBackupRules.isDangerousConfirm508("import"))
        assertFalse(VaultBackupRules.isDangerousConfirm508("export"))
    }
}
