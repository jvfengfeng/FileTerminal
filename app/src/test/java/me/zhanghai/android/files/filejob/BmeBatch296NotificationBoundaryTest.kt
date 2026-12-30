package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch296NotificationBoundaryTest {

    @Test fun clampedProgressBounds() {
        // 手工核算：正常区间原样；负值归零；已传超总量钳到总量；超 2GiB 钳到 Int.MAX_VALUE
        assertEquals(Pair(100, 40), FileJobNotificationRules.clampedProgress(100L, 40L))
        assertEquals(Pair(0, 0), FileJobNotificationRules.clampedProgress(-5L, -1L))
        assertEquals(Pair(100, 100), FileJobNotificationRules.clampedProgress(100L, 150L))
        assertEquals(Pair(Int.MAX_VALUE, Int.MAX_VALUE), FileJobNotificationRules.clampedProgress(5_000_000_000L, 6_000_000_000L))
        assertEquals(Pair(0, 0), FileJobNotificationRules.clampedProgress(0L, 10L))
    }

    @Test fun monotonicProgressNeverRegresses() {
        // 手工核算：当前小于上次已报时保留上次；负值按 0；当前更大时取当前
        assertEquals(60, FileJobNotificationRules.monotonicProgress(60, 40))
        assertEquals(80, FileJobNotificationRules.monotonicProgress(60, 80))
        assertEquals(0, FileJobNotificationRules.monotonicProgress(-1, -5))
        assertEquals(10, FileJobNotificationRules.monotonicProgress(-1, 10))
    }

    @Test fun notificationGuardsRegression() {
        // 既有口径回归：结构化失败文案门控与进度缩放不变
        assertEquals(true, FileJobNotificationRules.isStructuredFeedback("文件任务失败"))
        assertEquals(false, FileJobNotificationRules.isStructuredFeedback("unknown error"))
        assertEquals(false, FileJobNotificationRules.isStructuredFeedback(null))
        assertEquals(Pair(100, 50), FileJobNotificationRules.scaledProgress(100L, 50L))
        assertTrue(FileJobNotificationRules.shouldStartForegroundService(26))
        assertEquals(false, FileJobNotificationRules.shouldStartForegroundService(25))
    }
}
