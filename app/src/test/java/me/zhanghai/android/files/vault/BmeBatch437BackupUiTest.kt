package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第437批 保险箱备份导出与恢复界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch437BackupUiTest {

    @Test fun exportSuccessTextCapsLongNameInMiddle() {
        // 空名只留固定句：前缀16字加后缀10字共26字
        assertEquals("备份已导出到 Download/，请用原暗码妥善保管", VaultBackupRules.exportSuccessText437(null))
        assertEquals(26, VaultBackupRules.exportSuccessText437("").length)
        assertEquals(26, VaultBackupRules.exportSuccessText437("  ").length)
        // 常规名45字原样拼接共71字
        val regular = VaultBackupRules.exportSuccessText437("FileTerminal-vault-backup-20260101-120000.zip")
        assertEquals("备份已导出到 Download/FileTerminal-vault-backup-20260101-120000.zip，请用原暗码妥善保管", regular)
        assertEquals(71, regular.length)
        // 48字恰界原样共74字
        assertEquals(74, VaultBackupRules.exportSuccessText437("a".repeat(48)).length)
        // 49字中段省略：前24加省略号加尾23共48字，整句74字
        val capped49 = VaultBackupRules.exportSuccessText437("b".repeat(49))
        assertEquals("备份已导出到 Download/" + "b".repeat(24) + "…" + "b".repeat(23) + "，请用原暗码妥善保管", capped49)
        assertEquals(74, capped49.length)
        // 70字长名同样钳到74字且保尾扩展名
        val longName = "FileTerminal-vault-backup-" + "x".repeat(40) + ".zip"
        assertEquals(70, longName.length)
        val cappedLong = VaultBackupRules.exportSuccessText437(longName)
        assertEquals(74, cappedLong.length)
        assertTrue(cappedLong.contains("…"))
        assertTrue(cappedLong.endsWith(".zip，请用原暗码妥善保管"))
    }

    @Test fun importConfirmFooterGuardsAnomalousManifest() {
        // 正常尾行35字，正文57字加尾行共92字（第341/382批正文口径回归）
        assertEquals(57, VaultBackupRules.importConfirmBodyText().length)
        val footer = VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 42)
        assertEquals("\n\n备份导出时间：2026-01-01 12:00，含 42 个文件。", footer)
        assertEquals(35, footer.length)
        assertEquals(92, (VaultBackupRules.importConfirmBodyText() + footer).length)
        // 文件数1尾行34字
        assertEquals(34, VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 1).length)
        // 时间空/空白/null、文件数0/负回空串，不显误导行
        assertEquals("", VaultBackupRules.importConfirmFooter437("", 42))
        assertEquals("", VaultBackupRules.importConfirmFooter437(null, 42))
        assertEquals("", VaultBackupRules.importConfirmFooter437("   ", 42))
        assertEquals("", VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 0))
        assertEquals("", VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", -3))
    }

    @Test fun cancelledTextsPerTaskKind() {
        assertEquals("已取消导出备份", VaultBackupRules.backupCancelledText437("export"))
        assertEquals(7, VaultBackupRules.backupCancelledText437("export").length)
        assertEquals("已取消导入，已恢复原保险箱", VaultBackupRules.backupCancelledText437("import"))
        assertEquals(13, VaultBackupRules.backupCancelledText437("import").length)
        assertEquals("已取消校验备份", VaultBackupRules.backupCancelledText437("validate"))
        assertEquals(7, VaultBackupRules.backupCancelledText437("validate").length)
        assertEquals("已取消备份处理", VaultBackupRules.backupCancelledText437(null))
        assertEquals("已取消备份处理", VaultBackupRules.backupCancelledText437(""))
        assertEquals("已取消备份处理", VaultBackupRules.backupCancelledText437("EXPORT"))
        assertEquals("已取消备份处理", VaultBackupRules.backupCancelledText437("delete"))
        assertEquals(7, VaultBackupRules.backupCancelledText437(null).length)
    }

    @Test fun dangerousConfirmOnlyForRollbackDelete() {
        assertTrue(VaultBackupRules.isDangerousConfirm437("deleteRollback"))
        assertFalse(VaultBackupRules.isDangerousConfirm437("import"))
        assertFalse(VaultBackupRules.isDangerousConfirm437("export"))
        assertFalse(VaultBackupRules.isDangerousConfirm437(null))
        assertFalse(VaultBackupRules.isDangerousConfirm437(""))
        // 第341批回归：忙碌文案38字、失败120字钳制不变
        val busy = LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin")
        assertEquals(38, busy.length)
        assertEquals(120, VaultBackupRules.displayFailure341("X".repeat(130)).length)
        // 第382批回归：导入成功提示23/75字不变
        assertEquals(23, VaultBackupRules.importSuccessTipText(null).length)
        assertEquals(75, VaultBackupRules.importSuccessTipText("vault.rollback.123").length)
    }
}
