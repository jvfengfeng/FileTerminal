package me.zhanghai.android.files.filelist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch174 keyboard shortcut guard pure logic tests. */
class BmeBatch174KeyboardShortcutTest {

    @Test fun dispatchOnlyWhenActiveAndNotTextInput() {
        assertTrue(KeyboardShortcutRules.shouldDispatchToActionMode(true, false))
        assertFalse(KeyboardShortcutRules.shouldDispatchToActionMode(true, true))
        assertFalse(KeyboardShortcutRules.shouldDispatchToActionMode(false, false))
        assertFalse(KeyboardShortcutRules.shouldDispatchToActionMode(false, true))
    }

    @Test fun searchExpandedIsTextInput() {
        assertTrue(KeyboardShortcutRules.isTextInputActive(true))
        assertFalse(KeyboardShortcutRules.isTextInputActive(false))
        // Combined hand-check: searching blocks dispatch, collapsed allows it.
        assertFalse(KeyboardShortcutRules.shouldDispatchToActionMode(true, KeyboardShortcutRules.isTextInputActive(true)))
        assertTrue(KeyboardShortcutRules.shouldDispatchToActionMode(true, KeyboardShortcutRules.isTextInputActive(false)))
    }
}
