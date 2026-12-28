package me.zhanghai.android.files.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch190ShortcutTest {

    @Test fun externalTargetGate() {
        // 本地存活放行；已删拦截；归档内部路径放行（由归档服务处理）；空路径拦截
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", true, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", false, false))
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.zip", false, true))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget(null, true, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("", true, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("   ", false, false))
    }

    @Test fun vaultDisplayNamePlaceholder() {
        // 保险箱未解锁占位；解锁用真名；本地不受解锁影响
        assertEquals("保险箱文件", ShortcutEntryRules.displayName("v:node-1", "秘密小说.txt", false))
        assertEquals("秘密小说.txt", ShortcutEntryRules.displayName("v:node-1", "秘密小说.txt", true))
        assertEquals("普通小说.txt", ShortcutEntryRules.displayName("f:/sdcard/a.txt", "普通小说.txt", false))
        assertEquals("普通小说.txt", ShortcutEntryRules.displayName("f:/sdcard/a.txt", "普通小说.txt", true))
    }
}
