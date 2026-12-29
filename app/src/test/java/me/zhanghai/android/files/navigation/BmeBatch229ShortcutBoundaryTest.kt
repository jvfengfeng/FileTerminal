package me.zhanghai.android.files.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch229ShortcutBoundaryTest {

    @Test fun disableOnDeleteOnlyForLinuxNonBlank() {
        assertTrue(BookmarkEntryRules.shouldDisableShortcutOnDelete("/sdcard/a.txt", true))
        assertFalse(BookmarkEntryRules.shouldDisableShortcutOnDelete("/sdcard/a.txt", false))
        assertFalse(BookmarkEntryRules.shouldDisableShortcutOnDelete("", true))
        assertFalse(BookmarkEntryRules.shouldDisableShortcutOnDelete("  ", true))
        assertFalse(BookmarkEntryRules.shouldDisableShortcutOnDelete("", false))
    }

    @Test fun updateKeepsOldId() {
        assertEquals("/sdcard/old.txt", BookmarkEntryRules.shortcutIdForUpdate("/sdcard/old.txt"))
        assertEquals("", BookmarkEntryRules.shortcutIdForUpdate(""))
    }

    @Test fun pinRequestGatedByLauncherSupport() {
        assertTrue(BookmarkEntryRules.shouldRequestPinShortcut(true))
        assertFalse(BookmarkEntryRules.shouldRequestPinShortcut(false))
    }

    @Test fun renameGateUnchanged() {
        assertTrue(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/b.txt", true))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/a.txt", true))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("/sdcard/a.txt", "/sdcard/b.txt", false))
        assertFalse(BookmarkEntryRules.shouldUpdateShortcutOnRename("", "/sdcard/b.txt", true))
    }
}
