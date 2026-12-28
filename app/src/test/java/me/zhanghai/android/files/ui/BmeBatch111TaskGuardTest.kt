package me.zhanghai.android.files.ui

import me.zhanghai.android.files.filejob.ZipArchiveRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch111TaskGuardTest {

    @Test fun backupGuards() {
        // 空闲可启动；运行中（busyText 非空）三入口皆拒
        assertTrue(VaultTaskGuard.canStartBackupExport(null))
        assertFalse(VaultTaskGuard.canStartBackupExport("正在导出加密备份…"))
        assertTrue(VaultTaskGuard.canStartBackupImport(null))
        assertFalse(VaultTaskGuard.canStartBackupImport("正在导入备份…"))
        assertTrue(VaultTaskGuard.canValidateBackup(null))
        assertFalse(VaultTaskGuard.canValidateBackup("正在校验备份完整性…"))
        assertEquals("正在导出加密备份…", VaultTaskGuard.backupBusyLabel(true))
        assertEquals("正在处理备份…", VaultTaskGuard.backupBusyLabel(false))
    }

    @Test fun uniqueTmpNames() {
        // 同目标不同 nonce 必得不同 tmp 名；同 nonce 同名（确定性）
        assertEquals("a.zip.tmp67.123", ZipArchiveRules.uniqueTmpName("a.zip", 123L))
        assertEquals("a.zip.tmp67.123", ZipArchiveRules.uniqueTmpName("a.zip", 123L))
        assertFalse(ZipArchiveRules.uniqueTmpName("a.zip", 1L) == ZipArchiveRules.uniqueTmpName("a.zip", 2L))
    }
}
