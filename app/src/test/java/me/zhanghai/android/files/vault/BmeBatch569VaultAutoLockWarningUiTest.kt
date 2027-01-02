
package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import me.zhanghai.android.files.settings.SettingValueRules
import org.junit.Test

// 第569批：保险箱自动锁定倒计时与警告界面 UI 复查纯逻辑（手工核算）。
// 1) PasscodeInputRules.vaultLockedExitToast569：四处界面锁定退出 Toast 曾解锁分档（自动/已上锁/本地空）。
// 2) PasscodeInputRules.autoLockRowContentDescription569：自动锁定设置行读屏完整摘要（永不档警告不截断）。
// 既有口径回归：420/501 锁 Toast 与标题、222/275 自动锁定调度与代次、433 行摘要与 420 同源、558 播放器分档。
class BmeBatch569VaultAutoLockWarningUiTest {

    @Test fun vaultLockedExitToast569() {
        // 保险箱作用域：曾解锁回自动上锁句、从未解锁回已上锁句（冷启动未解锁不得误报，修四处硬编码三参恒报）
        assertEquals("保险箱已自动上锁", PasscodeInputRules.vaultLockedExitToast569(true, true))
        assertEquals("保险箱已上锁", PasscodeInputRules.vaultLockedExitToast569(true, false))
        // 本地作用域恒空不弹（两态一致）
        assertEquals("", PasscodeInputRules.vaultLockedExitToast569(false, true))
        assertEquals("", PasscodeInputRules.vaultLockedExitToast569(false, false))
    }

    @Test fun autoLockRowDesc569() {
        // 四档读屏回完整摘要同源（分钟口径同 420/433，永不档回完整警告句）
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockRowContentDescription569(60L))
        assertEquals("离开保险箱界面 5 分钟后自动上锁", PasscodeInputRules.autoLockRowContentDescription569(300L))
        assertEquals("离开保险箱界面 15 分钟后自动上锁", PasscodeInputRules.autoLockRowContentDescription569(900L))
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", PasscodeInputRules.autoLockRowContentDescription569(0L))
        // 非法值按 60 秒归一同 420/433（不落 else 无档位句）
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockRowContentDescription569(12345L))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockRowContentDescription569(-5L))
    }

    @Test fun regression420_501_222_275_433_558() {
        // 420：锁 Toast 三参门本体不变（569 为其四处接线的两参分档超集，420 函数保留兼容）
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedToastText420(true, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, false, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(false, true, true))
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedNoticeLine420(true, true))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(false, true))
        // 501：标题分档本体不变（569 Toast 与其同词分工）
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedTitle501(true))
        assertEquals("保险箱已上锁", PasscodeInputRules.lockedTitle501(false))
        // 558：播放器三参分档委托 569 后口径不变（nowLocked=false 仍恒空）
        assertEquals("保险箱已自动上锁", PasscodeInputRules.playerLockedToast558(true, true, true))
        assertEquals("保险箱已上锁", PasscodeInputRules.playerLockedToast558(true, false, true))
        assertEquals("", PasscodeInputRules.playerLockedToast558(true, true, false))
        assertEquals("", PasscodeInputRules.playerLockedToast558(false, true, true))
        // 222：倒计时启动门本体不变（569 只改锁定后提示文案，不动何时计）
        assertEquals(true, VaultAutoLock.shouldScheduleLock(60L, true, false, 0))
        assertEquals(false, VaultAutoLock.shouldScheduleLock(60L, true, false, 1))
        assertEquals(false, VaultAutoLock.shouldScheduleLock(60L, true, true, 0))
        assertEquals(false, VaultAutoLock.shouldScheduleLock(0L, true, false, 0))
        // 275：代次防提前上锁本体不变
        assertEquals(true, VaultAutoLock.shouldFireScheduledLock(3L, 3L, true, false, 0))
        assertEquals(false, VaultAutoLock.shouldFireScheduledLock(2L, 3L, true, false, 0))
        assertEquals(4L, VaultAutoLock.nextGenerationAfterStop(3L))
        // 433：行摘要与 420/569 同源不变（569 仅补读屏不改摘要本体）
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", SettingValueRules.autoLockSummary433("0"))
        assertEquals("离开保险箱界面 5 分钟后自动上锁", SettingValueRules.autoLockSummary433("300"))
        assertEquals(PasscodeInputRules.autoLockSummary420(300L), SettingValueRules.autoLockSummary433("300"))
    }
}
