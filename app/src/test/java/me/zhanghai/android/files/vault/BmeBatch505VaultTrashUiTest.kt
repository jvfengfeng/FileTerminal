package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.DialogText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第505批：保险箱回收站界面纯逻辑（手工核算）。
// 1) 待清理段高亮谓词：真过期与未知时间均属待清理段，时钟回拨与未到期不属。
// 2) 副行日期段缩短：完整日期时间只取前 10 字日期保状态段，短串与空原样。
// 3) 空态谓词：计数非正为空态，计数为正非空（同步索引读无加载态，空恒为空）。
// 既有口径回归：457 副行拼装与 error 色判定、392 空态单显、244 去总数提醒行、
// 危险文案判定（彻底删除/清空归危险，恢复不归）、长名 28 字尾截与确认名截断。
class BmeBatch505VaultTrashUiTest {

    private fun reminder(top: Int, expired: Int): VaultTrashReminder.Reminder =
        VaultTrashReminder.Reminder(
            topCount = top, fileCount = top, bytes = 1024L,
            expiredCount = expired, expiredBytes = 0L,
            oldestDays = 3, hasExpired = expired > 0
        )

    @Test fun needsCleanupHighlight505() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day
        assertTrue(VaultTrash.needsCleanupHighlight505(now - 30L * day, now))
        assertTrue(VaultTrash.needsCleanupHighlight505(now - 45L * day, now))
        assertTrue(VaultTrash.needsCleanupHighlight505(0L, now))
        assertTrue(VaultTrash.needsCleanupHighlight505(-1L, now))
        assertFalse(VaultTrash.needsCleanupHighlight505(now - 29L * day, now))
        assertFalse(VaultTrash.needsCleanupHighlight505(now + day, now))
        assertFalse(VaultTrash.needsCleanupHighlight505(now, now))
    }

    @Test fun sublineDateText505() {
        assertEquals("2026-01-01", VaultTrash.sublineDateText505("2026-01-01 10:00"))
        assertEquals("2026-01-01", VaultTrash.sublineDateText505("2026-01-01"))
        assertEquals("2026-01", VaultTrash.sublineDateText505("2026-01"))
        assertEquals("", VaultTrash.sublineDateText505(""))
        assertEquals("", VaultTrash.sublineDateText505(null))
        assertEquals("2026-01-01", VaultTrash.sublineDateText505("  2026-01-01 10:00  "))
    }

    @Test fun emptyTrash505Predicate() {
        assertTrue(VaultTrash.isEmptyTrash505(0))
        assertTrue(VaultTrash.isEmptyTrash505(-3))
        assertFalse(VaultTrash.isEmptyTrash505(1))
        assertFalse(VaultTrash.isEmptyTrash505(12))
    }

    @Test fun rowSublineAndErrorRegression457() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day
        assertEquals(
            "1.0 KB · 剩余 15 天 · 2026-01-01",
            VaultTrash.rowSubline457("1.0 KB", null, VaultTrash.sublineDateText505("2026-01-01 10:00"), now - 15L * day, now)
        )
        assertEquals(
            "1.0 KB · 已过期，待清理 · 2026-01-01",
            VaultTrash.rowSubline457("1.0 KB", null, VaultTrash.sublineDateText505("2026-01-01 00:00"), now - 30L * day, now)
        )
        assertEquals(
            "1.0 KB · 删除时间未知，待清理",
            VaultTrash.rowSubline457("1.0 KB", null, "2070-01-01 00:00", 0L, now)
        )
        assertTrue(VaultTrash.statusUsesError457(now - 30L * day, now))
        assertFalse(VaultTrash.statusUsesError457(now - 29L * day, now))
        assertFalse(VaultTrash.statusUsesError457(0L, now))
    }

    @Test fun reminderDedupRegression392And244() {
        // 空时提醒行回空串只留空态一处（392）；非空去掉总数段（244），过期段保留
        assertEquals("", VaultTrashReminder.reminderLineWithoutCountOnce392(reminder(0, 0)) { "1.0 KB" })
        assertEquals("占用 1.0 KB · 最旧已删除 3 天", VaultTrashReminder.reminderLineWithoutCountOnce392(reminder(2, 0)) { "1.0 KB" })
        assertEquals("占用 1.0 KB · 最旧已删除 3 天 · 其中 1 项已过期", VaultTrashReminder.reminderLineWithoutCountOnce392(reminder(3, 1)) { "1.0 KB" })
        assertFalse(VaultTrashReminder.shouldShowPurgeExpired457(reminder(3, 3)))
        assertTrue(VaultTrashReminder.shouldShowPurgeExpired457(reminder(4, 1)))
        // 锁定提醒只含数量与天数，不含大小与名（锁定时不泄露口径）
        assertEquals("回收站共 3 项 · 最旧已删除 3 天 · 其中 1 项已过期", VaultTrashReminder.lockedLine(reminder(3, 1)))
    }

    @Test fun dangerAndLongNameRegression505() {
        assertTrue(DialogText.isDangerousLabel("彻底删除"))
        assertTrue(DialogText.isDangerousLabel("清空回收站"))
        assertTrue(DialogText.isDangerousLabel("一键清空过期条目"))
        assertFalse(DialogText.isDangerousLabel("恢复"))
        assertFalse(DialogText.isDangerousLabel(""))
        assertFalse(DialogText.isDangerousLabel(null))
        val longName505 = "a".repeat(35)
        val clipped505 = DialogText.ellipsizeOneLine(longName505)
        assertEquals(28, clipped505.length)
        assertTrue(clipped505.endsWith("…"))
        assertEquals("短名", DialogText.ellipsizeOneLine("短名"))
    }
}