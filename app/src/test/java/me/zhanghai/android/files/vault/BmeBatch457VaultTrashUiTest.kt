package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch457VaultTrashUiTest {

    private fun reminder(top: Int, expired: Int): VaultTrashReminder.Reminder =
        VaultTrashReminder.Reminder(
            topCount = top, fileCount = top, bytes = 0L,
            expiredCount = expired, expiredBytes = 0L,
            oldestDays = 0, hasExpired = expired > 0
        )

    @Test fun rowSublineStatusFirstAndFolderCounts() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day
        // 普通文件：大小段在前，状态段在删除日期前（日期尾随），顺序为大小 · 剩余天数 · 日期
        assertEquals(
            "1.0 KB · 剩余 15 天 · 2026-01-01 10:00",
            VaultTrash.rowSubline457("1.0 KB", null, "2026-01-01 10:00", now - 15L * day, now)
        )
        // 文件夹：kind 加括号内子树文件数与占用，状态段随后
        assertEquals(
            "文件夹（3 个文件 · 2.0 KB） · 剩余 29 天 · 2026-01-02 08:00",
            VaultTrash.rowSubline457("文件夹", "3 个文件 · 2.0 KB", "2026-01-02 08:00", now - day, now)
        )
        // 恰好满 30 天算过期
        assertEquals(
            "1.0 KB · 已过期，待清理 · 2026-01-01 00:00",
            VaultTrash.rowSubline457("1.0 KB", null, "2026-01-01 00:00", now - 30L * day, now)
        )
        // 未知时间：不拼日期、不显剩余 30 天误导文，只报状态
        assertEquals(
            "1.0 KB · 删除时间未知，待清理",
            VaultTrash.rowSubline457("1.0 KB", null, "2070-01-01 00:00", 0L, now)
        )
        // 时钟回拨：按剩余 30 天（沿用 VaultTrash.remainingDays 钳制）
        assertEquals(
            "1.0 KB · 剩余 30 天",
            VaultTrash.rowSubline457("1.0 KB", null, "", now + day, now)
        )
        // 空 kind 且有文件夹信息：只显文件夹信息不留空括号
        assertEquals(
            "3 个文件 · 2.0 KB · 剩余 29 天",
            VaultTrash.rowSubline457(" ", "3 个文件 · 2.0 KB", "", now - day, now)
        )
    }

    @Test fun statusUsesErrorOnlyTrueExpired() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day
        assertTrue(VaultTrash.statusUsesError457(now - 30L * day, now))
        assertFalse(VaultTrash.statusUsesError457(now - 29L * day, now))
        assertFalse(VaultTrash.statusUsesError457(0L, now))
        assertFalse(VaultTrash.statusUsesError457(now + day, now))
    }

    @Test fun purgeExpiredEntryHiddenWhenAllExpired() {
        // 全部过期：只留清空回收站一处全量出口
        assertFalse(VaultTrashReminder.shouldShowPurgeExpired457(reminder(top = 3, expired = 3)))
        // 部分过期：另显一键清空过期
        assertTrue(VaultTrashReminder.shouldShowPurgeExpired457(reminder(top = 4, expired = 1)))
        // 无过期与空回收站均不显
        assertFalse(VaultTrashReminder.shouldShowPurgeExpired457(reminder(top = 4, expired = 0)))
        assertFalse(VaultTrashReminder.shouldShowPurgeExpired457(reminder(top = 0, expired = 0)))
    }
}
