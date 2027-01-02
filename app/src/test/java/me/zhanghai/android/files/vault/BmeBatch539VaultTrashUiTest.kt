package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第539批：保险箱回收站界面 UI 复查纯逻辑（手工核算）。
// 1) trashRowContentDescription539：行读屏拼完整原名+完整副行，视觉 28 字截断/单行省略不变。
// 2) trashScrollTarget539：打开落首个待清理条目（与 needsCleanupHighlight505 同源），无待清理/空集回 -1。
// 既有口径回归：457 副行拼装与 error 色、505 待清理/日期缩短/空态、392/244 提醒行。
class BmeBatch539VaultTrashUiTest {

    private fun node(trashedAt: Long) = VaultNode(
        id = "n" + trashedAt.coerceAtLeast(0L), parentId = VaultTrash.TRASH_ROOT_ID,
        name = "a.txt", isDirectory = false, size = 0L, lastModified = 0L, wrappedKey = null, trashedAt = trashedAt
    )

    private val day = 24L * 60L * 60L * 1000L
    private val now = 100L * day

    @Test fun rowContentDescription() {
        // 手工核算：原名，副行（各自 trim），单侧空只回另一侧，双空回空串
        assertEquals(
            "秘密文件.jpg，1.0 KB · 剩余 15 天 · 2026-01-01",
            VaultTrash.trashRowContentDescription539("秘密文件.jpg", "1.0 KB · 剩余 15 天 · 2026-01-01")
        )
        assertEquals(
            "秘密文件.jpg，1.0 KB · 剩余 15 天 · 2026-01-01",
            VaultTrash.trashRowContentDescription539("  秘密文件.jpg  ", "  1.0 KB · 剩余 15 天 · 2026-01-01  ")
        )
        assertEquals("2.0 KB · 已过期，待清理", VaultTrash.trashRowContentDescription539("", "2.0 KB · 已过期，待清理"))
        assertEquals("a.txt", VaultTrash.trashRowContentDescription539("a.txt", "  "))
        assertEquals("", VaultTrash.trashRowContentDescription539(null, null))
        assertEquals("", VaultTrash.trashRowContentDescription539("  ", ""))
        // 长名读屏回完整原名（视觉仍经 DialogText 截 28 字，不在此口径截断）
        val longName = "a".repeat(40) + ".txt"
        assertEquals(44, longName.length)
        assertEquals(longName + "，剩余 1 天", VaultTrash.trashRowContentDescription539(longName, "剩余 1 天"))
    }

    @Test fun scrollTarget() {
        // 手工核算：[未到期, 已过期(满30天), 未知时间] -> 首个待清理下标 1
        val list = listOf(node(now - 15L * day), node(now - 30L * day), node(0L))
        assertEquals(1, VaultTrash.trashScrollTarget539(list, now))
        // 首条即待清理（未知时间）-> 0
        assertEquals(0, VaultTrash.trashScrollTarget539(listOf(node(0L), node(now - day)), now))
        // 无待清理回 -1（落首行）；含时钟回拨不算待清理
        assertEquals(-1, VaultTrash.trashScrollTarget539(listOf(node(now - day), node(now + day)), now))
        // 空集回 -1
        assertEquals(-1, VaultTrash.trashScrollTarget539(emptyList(), now))
        // 恰好 29 天未到期 -> -1；30 天整过期 -> 命中
        assertEquals(-1, VaultTrash.trashScrollTarget539(listOf(node(now - 29L * day)), now))
        assertEquals(0, VaultTrash.trashScrollTarget539(listOf(node(now - 30L * day)), now))
    }

    @Test fun regression457_505() {
        // 457：副行状态段在日期前、文件夹括号信息、未知时间口径逐值不变
        assertEquals(
            "1.0 KB · 剩余 15 天 · 2026-01-01 10:00",
            VaultTrash.rowSubline457("1.0 KB", null, "2026-01-01 10:00", now - 15L * day, now)
        )
        assertEquals(
            "1.0 KB · 删除时间未知，待清理",
            VaultTrash.rowSubline457("1.0 KB", null, "2070-01-01 00:00", 0L, now)
        )
        // 457：error 色仅真过期且时间已知；505：未知时间属待清理段但不染 error（两口径分工不变）
        assertTrue(VaultTrash.statusUsesError457(now - 30L * day, now))
        assertFalse(VaultTrash.statusUsesError457(0L, now))
        assertTrue(VaultTrash.needsCleanupHighlight505(0L, now))
        assertFalse(VaultTrash.needsCleanupHighlight505(now - 29L * day, now))
        // 505：副行日期缩为仅日期、空态谓词逐值不变
        assertEquals("2026-01-01", VaultTrash.sublineDateText505("2026-01-01 10:00"))
        assertEquals("", VaultTrash.sublineDateText505(null))
        assertTrue(VaultTrash.isEmptyTrash505(0))
        assertFalse(VaultTrash.isEmptyTrash505(1))
        // 62：剩余天数钳制不变（未知时间回 30、恰满30天回 0）
        assertEquals(30, VaultTrash.remainingDays(0L, now))
        assertEquals(0, VaultTrash.remainingDays(now - 30L * day, now))
    }
}
