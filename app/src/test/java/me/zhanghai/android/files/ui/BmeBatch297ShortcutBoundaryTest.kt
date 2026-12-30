package me.zhanghai.android.files.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch297ShortcutBoundaryTest {

    @Test fun apkActionFallsBackWhenTargetGone() {
        // 手工核算：目标存活保留记忆动作；已删或归档内路径回退询问；询问记忆原样
        assertEquals(ShortcutEntryRules.OpenApkDefaultActionKind.INSTALL, ShortcutEntryRules.effectiveApkAction(ShortcutEntryRules.OpenApkDefaultActionKind.INSTALL, true, false))
        assertEquals(ShortcutEntryRules.OpenApkDefaultActionKind.VIEW, ShortcutEntryRules.effectiveApkAction(ShortcutEntryRules.OpenApkDefaultActionKind.VIEW, true, false))
        assertEquals(ShortcutEntryRules.OpenApkDefaultActionKind.ASK, ShortcutEntryRules.effectiveApkAction(ShortcutEntryRules.OpenApkDefaultActionKind.INSTALL, false, false))
        assertEquals(ShortcutEntryRules.OpenApkDefaultActionKind.ASK, ShortcutEntryRules.effectiveApkAction(ShortcutEntryRules.OpenApkDefaultActionKind.VIEW, true, true))
        assertEquals(ShortcutEntryRules.OpenApkDefaultActionKind.ASK, ShortcutEntryRules.effectiveApkAction(ShortcutEntryRules.OpenApkDefaultActionKind.ASK, true, false))
    }

    @Test fun externalTargetAndVaultNameRegression() {
        // 第190批既有口径回归：目标须存活（归档内放行），保险箱未解锁标题占位
        assertEquals(true, ShortcutEntryRules.shouldOpenExternalTarget("/a/b.txt", true, false))
        assertEquals(false, ShortcutEntryRules.shouldOpenExternalTarget("/a/b.txt", false, false))
        assertEquals(true, ShortcutEntryRules.shouldOpenExternalTarget("/a/b.txt", false, true))
        assertEquals("保险箱文件", ShortcutEntryRules.displayName("v:abc", "秘密.txt", false))
        assertEquals("秘密.txt", ShortcutEntryRules.displayName("v:abc", "秘密.txt", true))
        assertEquals("本地.txt", ShortcutEntryRules.displayName("f:/sdcard/a.txt", "本地.txt", false))
    }
}
