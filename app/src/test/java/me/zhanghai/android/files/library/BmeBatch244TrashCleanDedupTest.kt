package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultTrashReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch244TrashCleanDedupTest {

    @Test fun displayParentPathDedup() {
        // 只显父目录去尾段重名；根/无分隔回退本身；空回空串；反斜杠归一
        assertEquals("/storage/emulated/0/DCIM", TrashRules.displayParentPath("/storage/emulated/0/DCIM/photo.jpg"))
        // 尾斜杠先去除再删尾段（目录名 DCIM 已在标题行）：父目录为上一级，与下一行文件父目录口径一致
        assertEquals("/storage/emulated/0", TrashRules.displayParentPath("/storage/emulated/0/DCIM/"))
        assertEquals("photo.jpg", TrashRules.displayParentPath("photo.jpg"))
        assertEquals("/photo.jpg", TrashRules.displayParentPath("/photo.jpg"))
        assertEquals("", TrashRules.displayParentPath(null))
        assertEquals("", TrashRules.displayParentPath(""))
        assertEquals("", TrashRules.displayParentPath("/"))
        val winPath = "C:\\dir\\file.txt"
        assertEquals("C:/dir", TrashRules.displayParentPath(winPath))
        // 既有口径复核：过期判定与序列化不变
        assertEquals(2592000000L, TrashRules.RETENTION_MS)
        assertEquals(true, TrashRules.isExpired(1000L, 1000L + TrashRules.RETENTION_MS))
    }

    @Test fun remainingAndStatusText() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 100L * dayMs
        val deleted = now - 29L * dayMs
        // 手工复算：remaining = 30d - 29d = 1d -> 向上取整 1 天
        assertEquals(1, TrashRules.remainingDays(deleted, now))
        assertEquals(30, TrashRules.remainingDays(now, now))
        assertEquals(0, TrashRules.remainingDays(now - 30L * dayMs, now))
        assertEquals(30, TrashRules.remainingDays(0L, now))
        assertEquals(30, TrashRules.remainingDays(now + dayMs, now))
        // 状态拼接：时间+文件夹+剩余；过期；未知时间
        assertEquals("2026-01-01 10:00 · 文件夹 · 剩余 1 天", TrashRules.deletedStatusText("2026-01-01 10:00", true, deleted, now))
        assertEquals("2026-01-01 10:00 · 已过期，待清理", TrashRules.deletedStatusText("2026-01-01 10:00", false, now - 30L * dayMs, now))
        assertEquals("待清理", TrashRules.deletedStatusText("", false, 0L, now))
        assertEquals("未知时间 · 待清理", TrashRules.deletedStatusText("未知时间", false, 0L, now))
        assertEquals("2026-01-01 10:00 · 剩余 15 天", TrashRules.deletedStatusText("2026-01-01 10:00", false, now - 15L * dayMs, now))
    }

    @Test fun cleanGroupsAndVaultReminderDedup() {
        // 分组行只报组数：顶部行已报总项数不双显
        assertEquals("共 3 组", CleanSummaryDedup.groupsLineGroupedOnly(3))
        assertEquals("", CleanSummaryDedup.groupsLineGroupedOnly(0))
        assertEquals("", CleanSummaryDedup.groupsLineGroupedOnly(-2))
        // 既有 groupsLine 口径复核不变
        assertEquals("共 3 组 · 5 项", CleanSummaryDedup.groupsLine(3, 5))
        // 保险箱去总数提醒行：标题带数场景只报占用与最旧/过期
        val r = VaultTrashReminder.Reminder(topCount = 4, fileCount = 3, bytes = 2048L, expiredCount = 1, expiredBytes = 1024L, oldestDays = 12, hasExpired = true)
        assertEquals("占用 2048 B · 最旧已删除 12 天 · 其中 1 项已过期", VaultTrashReminder.reminderLineWithoutCount(r) { VaultTrashReminder.formatBytes(it) })
        val empty = VaultTrashReminder.Reminder(topCount = 0, fileCount = 0, bytes = 0L, expiredCount = 0, expiredBytes = 0L, oldestDays = 0, hasExpired = false)
        assertEquals("回收站是空的。", VaultTrashReminder.reminderLineWithoutCount(empty) { VaultTrashReminder.formatBytes(it) })
        val clean = VaultTrashReminder.Reminder(topCount = 2, fileCount = 2, bytes = 1024L, expiredCount = 0, expiredBytes = 0L, oldestDays = 2, hasExpired = false)
        assertEquals("占用 1024 B · 最旧已删除 2 天", VaultTrashReminder.reminderLineWithoutCount(clean) { VaultTrashReminder.formatBytes(it) })
        // 既有全量提醒行口径复核不变（锁定/非弹窗场景仍带总数）
        assertTrue(VaultTrashReminder.reminderLine(r) { VaultTrashReminder.formatBytes(it) }.contains("回收站共 4 项"))
        assertTrue(VaultTrashReminder.lockedLine(r).contains("回收站共 4 项"))
    }
}
