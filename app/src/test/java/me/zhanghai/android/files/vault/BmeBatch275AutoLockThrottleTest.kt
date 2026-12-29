package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch275AutoLockThrottleTest {

    @Test fun scheduledLockFiresOnlyForCurrentGeneration() {
        assertTrue(VaultAutoLock.shouldFireScheduledLock(2L, 2L, true, false, 0))
        assertFalse(VaultAutoLock.shouldFireScheduledLock(1L, 2L, true, false, 0))
        assertFalse(VaultAutoLock.shouldFireScheduledLock(2L, 2L, false, false, 0))
        assertFalse(VaultAutoLock.shouldFireScheduledLock(2L, 2L, true, true, 0))
        assertFalse(VaultAutoLock.shouldFireScheduledLock(2L, 2L, true, false, 1))
    }

    @Test fun generationAdvancesMonotonically() {
        assertEquals(1L, VaultAutoLock.nextGenerationAfterStart(0L))
        assertEquals(2L, VaultAutoLock.nextGenerationAfterStart(1L))
        assertEquals(2L, VaultAutoLock.nextGenerationAfterStop(1L))
        assertEquals(1L, VaultAutoLock.nextGenerationAfterStop(0L))
    }

    @Test fun changePasscodeThrottledLineUsesSeconds() {
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.changePasscodeThrottledLine(42L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.changePasscodeThrottledLine(-5L))
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.tooManyAttemptsLine(42L))
    }

    @Test fun existingScheduleGateUnchanged() {
        assertTrue(VaultAutoLock.shouldScheduleLock(60L, true, false, 0))
        assertFalse(VaultAutoLock.shouldScheduleLock(0L, true, false, 0))
        assertFalse(VaultAutoLock.shouldScheduleLock(60L, true, true, 0))
    }
}
