package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch79TrashReminderTest {

    private val now = 1000000000000L
    private val dayMs = 24L * 60L * 60L * 1000L

    private fun fmt(bytes: Long): String = VaultTrashReminder.formatBytes(bytes)

    @Test fun emptyTrash() {
        val reminder = VaultTrashReminder.summarize(emptyList(), now)
        assertTrue(reminder.isEmpty)
        assertEquals(0, reminder.topCount)
        assertEquals(0, reminder.fileCount)
        assertEquals(0L, reminder.bytes)
        assertEquals(0, reminder.expiredCount)
        assertEquals(0L, reminder.expiredBytes)
        assertEquals(0, reminder.oldestDays)
        assertFalse(reminder.hasExpired)
        assertEquals("回收站是空的。", VaultTrashReminder.reminderLine(reminder) { fmt(it) })
        assertEquals("回收站是空的。", VaultTrashReminder.lockedLine(reminder))
        assertEquals("没有已过期的条目。", VaultTrashReminder.confirmLine(reminder))
        assertEquals(emptyList<String>(), VaultTrashReminder.expiredIds(emptyList(), now))
    }

    @Test fun expiredBoundaryAndAge() {
        // 恰满30天算过期；29天不算；时钟回拨不算；deletedAt<=0不算
        assertTrue(VaultTrash.isExpired(now - 30L * dayMs, now))
        assertFalse(VaultTrash.isExpired(now - 29L * dayMs, now))
        assertFalse(VaultTrash.isExpired(now + dayMs, now))
        assertFalse(VaultTrash.isExpired(0L, now))
        assertEquals(30, VaultTrashReminder.ageDays(now - 30L * dayMs, now))
        assertEquals(29, VaultTrashReminder.ageDays(now - 29L * dayMs - 3600000L, now))
        assertEquals(0, VaultTrashReminder.ageDays(now + dayMs, now))
        assertEquals(0, VaultTrashReminder.ageDays(0L, now))
    }

    @Test fun summarizeCounts() {
        val entries = listOf(
            VaultTrashReminder.Entry("a", 1000L, false, now - 31L * dayMs),
            VaultTrashReminder.Entry("b", 2000L, false, now - 5L * dayMs),
            VaultTrashReminder.Entry("c", 5000L, true, now - 40L * dayMs),
            VaultTrashReminder.Entry("d", 500L, false, now - 30L * dayMs)
        )
        val reminder = VaultTrashReminder.summarize(entries, now)
        assertEquals(4, reminder.topCount)
        assertEquals(3, reminder.fileCount)
        assertEquals(3500L, reminder.bytes)
        assertEquals(3, reminder.expiredCount)
        assertEquals(1500L, reminder.expiredBytes)
        assertEquals(40, reminder.oldestDays)
        assertTrue(reminder.hasExpired)
        assertEquals(listOf("a", "c", "d"), VaultTrashReminder.expiredIds(entries, now))
        assertEquals(
            "回收站共 4 项 · 占用 3500 B · 最旧已删除 40 天 · 其中 3 项已过期（超 30 天）",
            VaultTrashReminder.reminderLine(reminder) { fmt(it) }
        )
        assertEquals(
            "回收站共 4 项 · 最旧已删除 40 天 · 其中 3 项已过期",
            VaultTrashReminder.lockedLine(reminder)
        )
        assertEquals(
            "确定彻底删除已过期的 3 项吗？未过期的条目不会被删除，此操作不可恢复。",
            VaultTrashReminder.confirmLine(reminder)
        )
    }

    @Test fun noExpiredReminder() {
        val entries = listOf(
            VaultTrashReminder.Entry("x", 2048L, false, now - 2L * dayMs)
        )
        val reminder = VaultTrashReminder.summarize(entries, now)
        assertFalse(reminder.hasExpired)
        assertEquals(2, reminder.oldestDays)
        assertEquals(
            "回收站共 1 项 · 占用 2048 B · 最旧已删除 2 天",
            VaultTrashReminder.reminderLine(reminder) { fmt(it) }
        )
        assertEquals("回收站共 1 项 · 最旧已删除 2 天", VaultTrashReminder.lockedLine(reminder))
    }
}