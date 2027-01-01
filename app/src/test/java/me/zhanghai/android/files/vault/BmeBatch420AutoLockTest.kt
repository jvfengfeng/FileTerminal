package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** B420 locked notice, toast gate and auto lock summary pure logic. Expected values hand computed. */
class BmeBatch420AutoLockTest {

    @Test fun lockedNoticeGate() {
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedNoticeLine420(true, true))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(false, true))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(true, false))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(false, false))
    }

    @Test fun lockedToastGate() {
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedToastText420(true, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(false, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, false, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, true, false))
    }

    @Test fun autoLockSummaryPerOption() {
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockSummary420(60L))
        assertEquals("离开保险箱界面 5 分钟后自动上锁", PasscodeInputRules.autoLockSummary420(300L))
        assertEquals("离开保险箱界面 15 分钟后自动上锁", PasscodeInputRules.autoLockSummary420(900L))
        assertEquals("从不自动上锁（保险箱将一直保持解锁，隐私风险自担）", PasscodeInputRules.autoLockSummary420(0L))
        // normalize fallback: unknown falls back to 60s option
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockSummary420(12345L))
        assertEquals("离开保险箱界面 1 分钟后自动上锁", PasscodeInputRules.autoLockSummary420(-5L))
    }

    @Test fun throttleTextRegression() {
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 42L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", -3L))
        assertTrue(VaultAutoLock.normalize(999L) == 60L)
        assertTrue(VaultAutoLock.delayMsFor(0L) == null)
    }
}
