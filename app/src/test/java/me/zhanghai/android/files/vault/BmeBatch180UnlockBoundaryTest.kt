package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第180批：暗码解锁与自动上锁边界纯逻辑单测（断言手工复算）。UnlockThrottle 为 internal 同包可测；org.json 不涉及，纯逻辑无需 Robolectric。 */
class BmeBatch180UnlockBoundaryTest {

    @Test fun throttleFallbackPreservesMemoryOnParseFailure() {
        // 节流文件损坏时保留进入函数前的内存计数（第180批修复前置清零使回退恒零的问题）
        val kept = PasscodeInputRules.throttleFallbackOnParseFailure(7, 123_000L, 100_000L)
        assertEquals(7, kept.first)
        assertEquals(123_000L, kept.second)
        assertEquals(100_000L, kept.third)
        // 负值钳零（与既有钳制口径一致）
        val zeroed = PasscodeInputRules.throttleFallbackOnParseFailure(-3, -1L, -9L)
        assertEquals(0, zeroed.first)
        assertEquals(0L, zeroed.second)
        assertEquals(0L, zeroed.third)
    }

    @Test fun highWaterAdvanceOnRepeatedFailuresUnderRollback() {
        // 回拨期间多次失败：高水位须随到期时间单调前进（第180批口径手工复算）
        // 初始高水位 100_000，时钟回拨至 90_000，第 4 次失败退避 1000：到期 = 高水位(100000)+1000=101000
        val hw0 = UnlockThrottle.highWaterMs(100_000L, 90_000L)
        assertEquals(100_000L, hw0)
        val delay4 = UnlockThrottle.delayAfterFailure(4)
        assertEquals(1000L, delay4)
        val next1 = hw0 + delay4
        assertEquals(101_000L, next1)
        // 高水位仍只取真实最高墙钟（不抬到到期时间），否则剩余等待会被 effectiveNow 追到归零
        val hw1 = UnlockThrottle.highWaterMs(hw0, 90_000L)
        assertEquals(100_000L, hw1)
        // 第 5 次失败（仍回拨 90000）退避 2000：到期 = max(hw1+2000, next1) = 102000，且大于上次到期
        assertEquals(2000L, UnlockThrottle.delayAfterFailure(5))
        val next2 = maxOf(hw1 + 2000L, next1)
        assertEquals(102_000L, next2)
        assertTrue(next2 > next1)
        // 剩余按高水位口径：有效时刻 = max(高水位100000, 墙钟90000) = 100000，剩余 = 102000-100000 = 2000（回拨不缩短）
        assertEquals(2000L, UnlockThrottle.remainingMs(next2, 90_000L, hw1))
    }

    @Test fun autoLockOptionsAndDelay() {
        // 档位与默认、未知回退、0 不上锁（既有 VaultAutoLock 口径回归）
        assertEquals(60L, VaultAutoLock.normalize(60L))
        assertEquals(300L, VaultAutoLock.normalize(300L))
        assertEquals(0L, VaultAutoLock.normalize(0L))
        assertEquals(60L, VaultAutoLock.normalize(999L))
        assertEquals(60_000L, VaultAutoLock.delayMsFor(60L))
        assertEquals(900_000L, VaultAutoLock.delayMsFor(900L))
        assertEquals(null, VaultAutoLock.delayMsFor(0L))
        assertTrue(VaultAutoLock.shouldAutoLock(300L))
        assertFalse(VaultAutoLock.shouldAutoLock(0L))
    }

    @Test fun passcodeInputRejectsPasteAcceptsTyping() {
        // 逐字与删除放行、整段粘贴拒绝（第167批口径回归，与自动上锁计时无关面）
        assertTrue(PasscodeInputRules.acceptsChange("12", "123"))
        assertTrue(PasscodeInputRules.acceptsChange("123", "12"))
        assertTrue(PasscodeInputRules.acceptsChange("", "1"))
        assertFalse(PasscodeInputRules.acceptsChange("12", "123456"))
        assertFalse(PasscodeInputRules.acceptsChange("", "123456"))
    }
}
