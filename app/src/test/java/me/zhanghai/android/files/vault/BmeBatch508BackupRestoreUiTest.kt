package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第508批：保险箱备份导出/恢复界面纯逻辑（手工核算）。
// 1) 导出成功文案：文件名 437 的 48 字中段省略不变，新增清单文件数与总大小拼入；大小非正 0 B、条目非正 0。
// 2) 导入确认大小行：按 manifest 派生密文条目数（b/ 前缀）与总大小；空清单回空串不显行。
// 3) 危险确认判定：覆盖导入与删除回滚副本归危险（error 色），普通导出确认不归。
// 既有口径回归：437 成功旧句长度、取消三任务句、导入成功提示、341 失败 120 字钳制、382 进度比例、437 旧危险判定不变。
class BmeBatch508BackupRestoreUiTest {

    @Test fun exportSuccessText508() {
        // 手工核算：常规名 45 字原样，拼「（2 个文件，1.5 KB）」段
        assertEquals(
            "备份已导出到 Download/FileTerminal-vault-backup-20260101-120000.zip（2 个文件，1.5 KB），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508("FileTerminal-vault-backup-20260101-120000.zip", 2, 1536L)
        )
        // 恰 1KB 显示 1.0 KB；不足 1KB 直显字节；非正大小 0 B、非正条目钳 0
        assertEquals(
            "备份已导出到 Download/a.zip（1 个文件，1.0 KB），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508("a.zip", 1, 1024L)
        )
        assertEquals(
            "备份已导出到 Download/a.zip（3 个文件，512 B），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508("a.zip", 3, 512L)
        )
        assertEquals(
            "备份已导出到 Download/a.zip（0 个文件，0 B），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508("a.zip", -2, -5L)
        )
        // 空名只留固定句与计数段（名空仅防御，真实导出名恒非空）
        assertEquals(
            "备份已导出到 Download/（0 个文件，0 B），请用原暗码妥善保管",
            VaultBackupRules.exportSuccessText508(null, 0, 0L)
        )
        // 长名 49 字同 437 中段省略（前 24 加省略号加尾 23），计数段照拼不变
        val long508 = VaultBackupRules.exportSuccessText508("b".repeat(49), 2, 2048L)
        assertEquals(
            "备份已导出到 Download/" + "b".repeat(24) + "…" + "b".repeat(23) + "（2 个文件，2.0 KB），请用原暗码妥善保管",
            long508
        )
    }

    @Test fun importConfirmSizeLine508() {
        // 空与 null 清单回空串不显行（437 时间行守卫并存）
        assertEquals("", VaultBackupRules.importConfirmSizeLine508(null))
        assertEquals("", VaultBackupRules.importConfirmSizeLine508(emptyList()))
        // manifest 常规：2 必需 + 2 密文，总大小 100+200+1024+512=1836 -> 1.8 KB（手工复算 1836/1024=1.793 -> 1.8）
        val files508 = listOf(
            VaultBackupRules.EntryInfo("vault.json", 100L, "a".repeat(64)),
            VaultBackupRules.EntryInfo("index.bin", 200L, "b".repeat(64)),
            VaultBackupRules.EntryInfo("b/id1.bin", 1024L, "c".repeat(64)),
            VaultBackupRules.EntryInfo("b/id2.bin", 512L, "d".repeat(64))
        )
        assertEquals("\n密文条目 2 个，内容总大小 1.8 KB。", VaultBackupRules.importConfirmSizeLine508(files508))
        // 仅必需文件无密文：条目 0，总大小直显字节
        assertEquals(
            "\n密文条目 0 个，内容总大小 300 B。",
            VaultBackupRules.importConfirmSizeLine508(listOf(
                VaultBackupRules.EntryInfo("vault.json", 100L, "a".repeat(64)),
                VaultBackupRules.EntryInfo("index.bin", 200L, "b".repeat(64))
            ))
        )
        // 负 size 按 0 钳（totalSize 同口径），总量非正显 0 B
        assertEquals(
            "\n密文条目 1 个，内容总大小 0 B。",
            VaultBackupRules.importConfirmSizeLine508(listOf(
                VaultBackupRules.EntryInfo("b/id1.bin", -10L, "c".repeat(64))
            ))
        )
        // 拼在 437 时间行之后：行首换行与 437 尾行双换行不冲突
        val combined508 = VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 4) +
            VaultBackupRules.importConfirmSizeLine508(files508)
        assertEquals("\n\n备份导出时间：2026-01-01 12:00，含 4 个文件。\n密文条目 2 个，内容总大小 1.8 KB。", combined508)
    }

    @Test fun dangerousConfirm508DistinguishesOverwrite() {
        // 覆盖导入与删除回滚副本归危险，普通导出确认不归，空与未知不归
        assertTrue(VaultBackupRules.isDangerousConfirm508("import"))
        assertTrue(VaultBackupRules.isDangerousConfirm508("deleteRollback"))
        assertFalse(VaultBackupRules.isDangerousConfirm508("export"))
        assertFalse(VaultBackupRules.isDangerousConfirm508(null))
        assertFalse(VaultBackupRules.isDangerousConfirm508(""))
        assertFalse(VaultBackupRules.isDangerousConfirm508("IMPORT"))
        // 437 既有判定回归：仅删除回滚副本危险（旧入口仍在界面删回滚副本处使用）
        assertTrue(VaultBackupRules.isDangerousConfirm437("deleteRollback"))
        assertFalse(VaultBackupRules.isDangerousConfirm437("import"))
        assertFalse(VaultBackupRules.isDangerousConfirm437("export"))
    }

    @Test fun regression437And341And382() {
        // 437：旧成功句常规名原长 71 字、空名 26 字不变（508 为并存重载不改旧口径）
        assertEquals(26, VaultBackupRules.exportSuccessText437(null).length)
        assertEquals(71, VaultBackupRules.exportSuccessText437("FileTerminal-vault-backup-20260101-120000.zip").length)
        assertEquals("备份已导出到 Download/，请用原暗码妥善保管", VaultBackupRules.exportSuccessText437(null))
        // 437：取消三任务句不变
        assertEquals("已取消导出备份", VaultBackupRules.backupCancelledText437("export"))
        assertEquals("已取消导入，已恢复原保险箱", VaultBackupRules.backupCancelledText437("import"))
        assertEquals("已取消校验备份", VaultBackupRules.backupCancelledText437("validate"))
        assertEquals("已取消备份处理", VaultBackupRules.backupCancelledText437(null))
        // 437：导入确认正文 57 字、尾行守卫不变
        assertEquals(57, VaultBackupRules.importConfirmBodyText().length)
        assertEquals("", VaultBackupRules.importConfirmFooter437("", 42))
        assertEquals("", VaultBackupRules.importConfirmFooter437("2026-01-01 12:00", 0))
        // 437/382：导入成功提示 23/75 字、忙碌文案 38 字、失败 120 字钳制不变
        assertEquals(23, VaultBackupRules.importSuccessTipText(null).length)
        assertEquals(75, VaultBackupRules.importSuccessTipText("vault.rollback.123").length)
        assertEquals(38, LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin").length)
        assertEquals(120, VaultBackupRules.displayFailure341("X".repeat(130)).length)
        // 问题透出（校验失败原因类别）：清单损坏与格式不支持短文案原样，含详情拼装不变
        assertEquals("备份清单损坏或缺失", VaultBackupRules.problemText(VaultBackupRules.Problem.MANIFEST_INVALID, ""))
        assertEquals("备份格式版本不受支持：2", VaultBackupRules.problemText(VaultBackupRules.Problem.UNSUPPORTED_FORMAT, "2"))
    }
}