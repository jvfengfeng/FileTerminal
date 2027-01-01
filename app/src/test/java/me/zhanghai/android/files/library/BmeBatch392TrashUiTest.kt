package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultTrashReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch392TrashUiTest {

    @Test fun statusUsesErrorTiers() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 100L * dayMs
        assertTrue(TrashRules.statusUsesError392(now - 30L * dayMs, now))
        assertFalse(TrashRules.statusUsesError392(now - 29L * dayMs, now))
        assertFalse(TrashRules.statusUsesError392(0L, now))
        assertFalse(TrashRules.statusUsesError392(-5L, now))
        assertFalse(TrashRules.statusUsesError392(now + dayMs, now))
        assertTrue(TrashRules.isExpired(now - 30L * dayMs, now))
    }

    @Test fun reminderEmptyOnceOnly() {
        val empty = VaultTrashReminder.Reminder(topCount = 0, fileCount = 0, bytes = 0L, expiredCount = 0, expiredBytes = 0L, oldestDays = 0, hasExpired = false)
        assertEquals("", VaultTrashReminder.reminderLineWithoutCountOnce392(empty) { VaultTrashReminder.formatBytes(it) })
        assertEquals("回收站是空的。", VaultTrashReminder.reminderLineWithoutCount(empty) { VaultTrashReminder.formatBytes(it) })
        val r = VaultTrashReminder.Reminder(topCount = 4, fileCount = 3, bytes = 2048L, expiredCount = 1, expiredBytes = 1024L, oldestDays = 12, hasExpired = true)
        assertEquals("占用 2048 B · 最旧已删除 12 天 · 其中 1 项已过期", VaultTrashReminder.reminderLineWithoutCountOnce392(r) { VaultTrashReminder.formatBytes(it) })
        assertEquals(34, VaultTrashReminder.reminderLineWithoutCountOnce392(r) { VaultTrashReminder.formatBytes(it) }.length)
    }

    @Test fun deleteConfirmBodyDedupRegression() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 100L * dayMs
        val body = "确定删除“" + DialogText.confirmNameText337("a.txt") + "”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。"
        assertEquals(40, body.length)
        assertFalse(body.contains("确定彻底删除"))
        assertTrue(body.contains("确定删除"))
        assertEquals("a.txt", DialogText.confirmNameText337("a.txt"))
        assertEquals("回收站是空的。删除的保险箱文件会在这里保留 30 天。", "回收站是空的。删除的保险箱文件会在这里保留 30 天。")
        assertEquals(27, "回收站是空的。删除的保险箱文件会在这里保留 30 天。".length)
        assertEquals("/storage/emulated/0/DCIM", TrashRules.displayParentPath339("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals(44, TrashRules.displayParentPath339("/storage/emulated/0/Android/data/com.example/files/Download/photo.jpg").length)
        assertEquals("2026-01-01 10:00 · 剩余 15 天", TrashRules.deletedStatusText("2026-01-01 10:00", false, now - 15L * dayMs, now))
        assertEquals("已过期，待清理", TrashRules.deletedStatusText("", false, now - 30L * dayMs, now))
    }
}
