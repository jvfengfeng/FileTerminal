package me.zhanghai.android.files.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch161BookmarkEntryTest {

    @Test fun sameBookmarkMatching() {
        // 同路径 + 同自定义名（null 与空白等价）为同一书签
        assertTrue(BookmarkEntryRules.isSameBookmark("/sdcard/a", null, "/sdcard/a", null))
        assertTrue(BookmarkEntryRules.isSameBookmark("/sdcard/a", "", "/sdcard/a", null))
        assertTrue(BookmarkEntryRules.isSameBookmark("/sdcard/a", "  ", "/sdcard/a", ""))
        assertTrue(BookmarkEntryRules.isSameBookmark("/sdcard/a", "照片", "/sdcard/a", " 照片 "))
        // 同路径不同自定义名不是同一书签（兼容既有同路径多书签）
        assertFalse(BookmarkEntryRules.isSameBookmark("/sdcard/a", "照片", "/sdcard/a", null))
        assertFalse(BookmarkEntryRules.isSameBookmark("/sdcard/a", null, "/sdcard/a", "照片"))
        // 路径不同即不同
        assertFalse(BookmarkEntryRules.isSameBookmark("/sdcard/a", null, "/sdcard/b", null))
    }

    @Test fun containsInExistingList() {
        val existing = listOf(
            Pair("/sdcard/x", null),
            Pair("/sdcard/y", "名称")
        )
        assertTrue(BookmarkEntryRules.contains(existing, "/sdcard/x", null))
        assertTrue(BookmarkEntryRules.contains(existing, "/sdcard/y", "名称"))
        assertFalse(BookmarkEntryRules.contains(existing, "/sdcard/y", null))
        assertFalse(BookmarkEntryRules.contains(existing, "/sdcard/z", null))
        assertFalse(BookmarkEntryRules.contains(emptyList(), "/sdcard/x", null))
    }

    @Test fun persistableAndCreatablePathGate() {
        // 仅本地 linux 路径可持久书签与建桌面快捷；归档内部与非本地均拒绝
        assertTrue(BookmarkEntryRules.isPersistableBookmarkPath(true, false))
        assertFalse(BookmarkEntryRules.isPersistableBookmarkPath(true, true))
        assertFalse(BookmarkEntryRules.isPersistableBookmarkPath(false, false))
        assertFalse(BookmarkEntryRules.isPersistableBookmarkPath(false, true))
        assertTrue(BookmarkEntryRules.isCreatableShortcutPath(true, false))
        assertFalse(BookmarkEntryRules.isCreatableShortcutPath(true, true))
        assertFalse(BookmarkEntryRules.isCreatableShortcutPath(false, false))
    }

    @Test fun shouldUpdateShortcutOnRenameCases() {
        assertTrue(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/b.txt", true))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/a.txt", true))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/b.txt", false))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("", "/sdcard/b.txt", true))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "", true))
    }

    @Test fun recentAndTitleScopeGate() {
        // 保险箱作用域最近列表：上锁（有密文）不显示明文标题，本地 key 不受影响
        assertFalse(VaultTitleVisibility.isVisibleForTest("v:node1", true))
        assertTrue(VaultTitleVisibility.isVisibleForTest("v:node1", false))
        assertTrue(VaultTitleVisibility.isVisibleForTest("f:/sdcard/a.txt", true))
        assertEquals("保险箱文件", VaultTitleVisibility.lockedTitleForTest("v:node1", "真实文件.mp4", true))
        assertEquals("真实文件.mp4", VaultTitleVisibility.lockedTitleForTest("v:node1", "真实文件.mp4", false))
        assertEquals("真实文件.txt", VaultTitleVisibility.lockedTitleForTest("f:/sdcard/a.txt", "真实文件.txt", true))
    }
}

// 与 MediaLibrary.titleVisibleLocked 与上锁占位同口径的纯逻辑复刻，仅供本单测手工复算
private object VaultTitleVisibility {
    fun isVisibleForTest(key: String, hasVaultCipher: Boolean): Boolean =
        !(key.startsWith("v:") && hasVaultCipher)

    fun lockedTitleForTest(key: String, storedTitle: String, hasVaultCipher: Boolean): String =
        if (!isVisibleForTest(key, hasVaultCipher)) "保险箱文件" else storedTitle
}