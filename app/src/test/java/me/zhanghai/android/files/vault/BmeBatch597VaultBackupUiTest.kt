package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第597批：保险箱备份导出与恢复界面纯逻辑（手工核算）。
// 既有回归：508 完成句与导入大小行、437 时间行与取消句、341 失败钳制、544 正文整句读屏不变。
class BmeBatch597VaultBackupUiTest {

    @Test fun exportConfirmBodyText597() {
        assertEquals(
            "将把保险箱头部、加密索引与全部密文（2 个密文条目，内容共 1.5 KB）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。",
            VaultBackupRules.exportConfirmBodyText597(2, 1536L)
        )
        assertEquals(
            "将把保险箱头部、加密索引与全部密文（0 个密文条目，内容共 0 B）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。",
            VaultBackupRules.exportConfirmBodyText597(0, 0L)
        )
        assertEquals(
            "将把保险箱头部、加密索引与全部密文（0 个密文条目，内容共 0 B）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。",
            VaultBackupRules.exportConfirmBodyText597(-3, -5L)
        )
        assertEquals(
            "将把保险箱头部、加密索引与全部密文（1 个密文条目，内容共 1.0 KB）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。",
            VaultBackupRules.exportConfirmBodyText597(1, 1024L)
        )
        assertEquals(
            "将把保险箱头部、加密索引与全部密文（3 个密文条目，内容共 512 B）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。",
            VaultBackupRules.exportConfirmBodyText597(3, 512L)
        )
        assertFalse(VaultBackupRules.exportConfirmBodyText597(1, 1024L).contains("请妥善保管；"))
    }

    @Test fun rollbackDeleteBodyText597() {
        assertEquals("删除将永久移除导入前的原保险箱回滚副本，无法恢复。确定要删除吗？", VaultBackupRules.rollbackDeleteBodyText597())
        assertFalse(VaultBackupRules.rollbackDeleteBodyText597().contains("vault.rollback"))
    }

    @Test fun regression508_437_341_544() {
        assertEquals("备份已导出到 Download/a.zip（1 个文件，1.0 KB），请用原暗码妥善保管", VaultBackupRules.exportSuccessText508("a.zip", 1, 1024L))
        assertEquals("", VaultBackupRules.importConfirmFooter437("", 3))
        assertEquals(String(charArrayOf(10,10)) + "备份导出时间：2026-01-01 12:00，含 3 个文件。", VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 3))
        assertEquals("备份清单损坏或缺失", VaultBackupRules.displayFailure341("备份清单损坏或缺失"))
        val body544 = VaultBackupRules.importConfirmBodyContentDescription544("", 0, emptyList())
        assertTrue(body544.startsWith("导入将覆盖当前保险箱"))
        assertEquals("已取消导出备份", VaultBackupRules.backupCancelledText437("export"))
    }
}
