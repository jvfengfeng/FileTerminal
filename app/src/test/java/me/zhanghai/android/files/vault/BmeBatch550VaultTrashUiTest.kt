package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.DialogText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第550批：保险箱回收站清理界面 UI 复查纯逻辑（手工核算）。
// 1) restore/purgeButtonContentDescription550：行内两钮读屏拼完整原名（不截断、空名未命名条目）。
// 2) purgeConfirmContentDescription550：单条彻底删除确认正文读屏回完整原名整句（视觉 337 截断不变）。
// 既有口径回归：539 行读屏/落点、457 副行/error色、505 待清理/日期缩短/空态、392/244 提醒行、337 视觉截断。
class BmeBatch550VaultTrashUiTest {

    private fun node(trashedAt: Long) = VaultNode(
        id = "n" + trashedAt.coerceAtLeast(0L), parentId = VaultTrash.TRASH_ROOT_ID,
        name = "a.txt", isDirectory = false, size = 0L, lastModified = 0L, wrappedKey = null, trashedAt = trashedAt
    )

    private val day = 24L * 60L * 60L * 1000L
    private val now = 100L * day

    @Test fun buttonContentDescriptions550() {
        // 手工核算：恢复"<trim后原名>"，将移回原目录 / 彻底删除"<原名>"，不可恢复
        assertEquals("恢复\"秘密文件.jpg\"，将移回原目录", VaultTrash.restoreButtonContentDescription550("秘密文件.jpg"))
        assertEquals("彻底删除\"秘密文件.jpg\"，不可恢复", VaultTrash.purgeButtonContentDescription550("秘密文件.jpg"))
        // 两侧空白 trim；同名异条目钮读屏可区分对象（动作词不同亦可分）
        assertEquals("恢复\"a.txt\"，将移回原目录", VaultTrash.restoreButtonContentDescription550("  a.txt  "))
        // 空名/纯空白/ null 回未命名条目（不回空引号、不拼空段）
        assertEquals("恢复\"未命名条目\"，将移回原目录", VaultTrash.restoreButtonContentDescription550(null))
        assertEquals("恢复\"未命名条目\"，将移回原目录", VaultTrash.restoreButtonContentDescription550(""))
        assertEquals("彻底删除\"未命名条目\"，不可恢复", VaultTrash.purgeButtonContentDescription550("   "))
        // 长名不截断：完整原名进钮读屏（与 539 行整名同源，视觉两钮文仍短词不变）
        val longName = "a".repeat(40) + ".txt"
        assertEquals(44, longName.length)
        assertEquals("恢复\"$longName\"，将移回原目录", VaultTrash.restoreButtonContentDescription550(longName))
        assertEquals("彻底删除\"$longName\"，不可恢复", VaultTrash.purgeButtonContentDescription550(longName))
        // 两动作词不可混：恢复钮不含不可恢复误导段、删除钮不含移回原目录
        assertFalse(VaultTrash.restoreButtonContentDescription550("a.txt").contains("不可恢复"))
        assertFalse(VaultTrash.purgeButtonContentDescription550("a.txt").contains("移回原目录"))
    }

    @Test fun purgeConfirmContentDescription550() {
        // 手工核算：确定彻底删除“<完整原名>”吗？此操作不可恢复。
        assertEquals("确定彻底删除“秘密文件.jpg”吗？此操作不可恢复。", VaultTrash.purgeConfirmContentDescription550("秘密文件.jpg"))
        assertEquals("确定彻底删除“a.txt”吗？此操作不可恢复。", VaultTrash.purgeConfirmContentDescription550("  a.txt  "))
        // 空名回未命名条目（视觉正文原走 confirmNameText337 空回空串形如 “”，读屏不拼空引号）
        assertEquals("确定彻底删除“未命名条目”吗？此操作不可恢复。", VaultTrash.purgeConfirmContentDescription550(null))
        assertEquals("确定彻底删除“未命名条目”吗？此操作不可恢复。", VaultTrash.purgeConfirmContentDescription550("  "))
        // 长名完整保留（区别于视觉 337 保尾28字截断）
        val longName = "a".repeat(40) + ".txt"
        assertEquals("确定彻底删除“$longName”吗？此操作不可恢复。", VaultTrash.purgeConfirmContentDescription550(longName))
        // 视觉口径不变：337 短名原样、空回空串、长名截断保扩展（550 只补读屏不改此函数）
        assertEquals("a.txt", DialogText.confirmNameText337("a.txt"))
        assertEquals("", DialogText.confirmNameText337(null))
        assertTrue(DialogText.confirmNameText337(longName).length == 28)
        assertTrue(DialogText.confirmNameText337(longName).endsWith(".txt"))
    }

    @Test fun regression539_457_505_392() {
        // 539：行读屏完整原名+副行、落点首待清理不变
        assertEquals("秘密文件.jpg，剩余 15 天", VaultTrash.trashRowContentDescription539("秘密文件.jpg", "剩余 15 天"))
        assertEquals(1, VaultTrash.trashScrollTarget539(listOf(node(now - 15L * day), node(now - 30L * day)), now))
        assertEquals(-1, VaultTrash.trashScrollTarget539(emptyList(), now))
        // 457：副行状态段在日期前、error 色仅真已知过期不变
        assertEquals("1.0 KB · 剩余 15 天 · 2026-01-01 10:00", VaultTrash.rowSubline457("1.0 KB", null, "2026-01-01 10:00", now - 15L * day, now))
        assertTrue(VaultTrash.statusUsesError457(now - 30L * day, now))
        assertFalse(VaultTrash.statusUsesError457(0L, now))
        // 505：待清理/日期缩短/空态不变
        assertTrue(VaultTrash.needsCleanupHighlight505(0L, now))
        assertEquals("2026-01-01", VaultTrash.sublineDateText505("2026-01-01 10:00"))
        assertTrue(VaultTrash.isEmptyTrash505(0))
        assertFalse(VaultTrash.isEmptyTrash505(1))
        // 392/244：空回收站提醒回空串只留空态一处；非空走去总数口径；457 全过期隐藏一键钮防双红钮
        val empty = VaultTrashReminder.Reminder(0, 0, 0L, 0, 0L, 0, false)
        assertEquals("", VaultTrashReminder.reminderLineWithoutCountOnce392(empty) { "0 B" })
        val nonEmpty = VaultTrashReminder.Reminder(3, 3, 3072L, 1, 1024L, 15, true)
        val line392 = VaultTrashReminder.reminderLineWithoutCountOnce392(nonEmpty) { "3.0 KB" }
        assertFalse(line392.contains("共 3 项"))
        assertFalse(line392.contains("回收站共"))
        assertTrue(VaultTrashReminder.shouldShowPurgeExpired457(nonEmpty))
        val allExpired = VaultTrashReminder.Reminder(2, 2, 2048L, 2, 2048L, 40, true)
        assertFalse(VaultTrashReminder.shouldShowPurgeExpired457(allExpired))
    }
}
