package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch230NotificationBoundaryTest {

    @Test fun foregroundServiceGateBySdk() {
        assertFalse(FileJobNotificationRules.shouldStartForegroundService(21))
        assertFalse(FileJobNotificationRules.shouldStartForegroundService(25))
        assertTrue(FileJobNotificationRules.shouldStartForegroundService(26))
        assertTrue(FileJobNotificationRules.shouldStartForegroundService(31))
        assertTrue(FileJobNotificationRules.shouldStartForegroundService(34))
    }

    @Test fun runJobWithoutNotificationPermissionDegrades() {
        assertTrue(FileJobNotificationRules.shouldRunJobWithoutNotificationPermission(false))
        assertFalse(FileJobNotificationRules.shouldRunJobWithoutNotificationPermission(true))
    }

    @Test fun zipMonotonicThrottleMatchesSharedRule() {
        assertTrue(FileJobNotificationRules.shouldPostZipNotificationMonotonic(0L, 1000L, 500L))
        assertFalse(FileJobNotificationRules.shouldPostZipNotificationMonotonic(1000L, 1499L, 500L))
        assertTrue(FileJobNotificationRules.shouldPostZipNotificationMonotonic(1000L, 1500L, 500L))
        assertTrue(FileJobNotificationRules.shouldPostZipNotificationMonotonic(2000L, 1000L, 500L))
        assertEquals(BackgroundPowerRules.shouldPostNotification(1000L, 1499L, 500L), FileJobNotificationRules.shouldPostZipNotificationMonotonic(1000L, 1499L, 500L))
    }

    @Test fun structuredFeedbackUnchanged() {
        assertTrue(FileJobNotificationRules.isStructuredFeedback("文件任务失败，请稍后重试"))
        assertFalse(FileJobNotificationRules.isStructuredFeedback("java.io.IOException: No space left"))
    }
}
