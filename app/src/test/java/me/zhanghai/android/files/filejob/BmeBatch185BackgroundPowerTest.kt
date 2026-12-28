package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第185批：低电量与后台限制纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch185BackgroundPowerTest {

    @Test fun wakeLockTimeoutAndHoldRules() {
        // 安全上界十分钟 600000；零负归一上界、正值钳上界、小于上界原样；持有仅在跑数大于零
        assertEquals(600000L, BackgroundPowerRules.WAKE_LOCK_TIMEOUT_MS)
        assertEquals(600000L, BackgroundPowerRules.wakeLockTimeoutMs(0L))
        assertEquals(600000L, BackgroundPowerRules.wakeLockTimeoutMs(-1L))
        assertEquals(600000L, BackgroundPowerRules.wakeLockTimeoutMs(900000L))
        assertEquals(300000L, BackgroundPowerRules.wakeLockTimeoutMs(300000L))
        assertTrue(BackgroundPowerRules.shouldHoldWakeLock(1))
        assertTrue(BackgroundPowerRules.shouldHoldWakeLock(3))
        assertFalse(BackgroundPowerRules.shouldHoldWakeLock(0))
        assertFalse(BackgroundPowerRules.shouldHoldWakeLock(-1))
    }

    @Test fun notificationThrottleRules() {
        // 从未发必发；间隔 500：499 不发、500 发；下限锚点：间隔 100 按 500 算（499 不发、500 发）；时钟回绕必发；负上次必发
        assertTrue(BackgroundPowerRules.shouldPostNotification(0L, 1000L, 500L))
        assertTrue(BackgroundPowerRules.shouldPostNotification(-5L, 1000L, 500L))
        assertFalse(BackgroundPowerRules.shouldPostNotification(1000L, 1499L, 500L))
        assertTrue(BackgroundPowerRules.shouldPostNotification(1000L, 1500L, 500L))
        assertFalse(BackgroundPowerRules.shouldPostNotification(1000L, 1499L, 100L))
        assertTrue(BackgroundPowerRules.shouldPostNotification(1000L, 1500L, 100L))
        assertTrue(BackgroundPowerRules.shouldPostNotification(2000L, 1000L, 500L))
        assertEquals(500L, BackgroundPowerRules.NOTIFICATION_MIN_INTERVAL_MS)
    }

    @Test fun restartedServiceModeRules() {
        // 明确启动必粘、无意图零任务不粘、无意图有任务粘
        assertEquals(1, BackgroundPowerRules.restartedServiceMode(true, 0))
        assertEquals(1, BackgroundPowerRules.restartedServiceMode(true, 2))
        assertEquals(1, BackgroundPowerRules.restartedServiceMode(false, 1))
        assertEquals(2, BackgroundPowerRules.restartedServiceMode(false, 0))
    }
}
