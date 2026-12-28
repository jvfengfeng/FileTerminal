package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch158FileJobNotificationTest {

    @Test fun zipThrottleFirstAndInterval() {
        // 首发(las=0)必发
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(0L, 0L, 500L))
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(0L, 100L, 500L))
        // 间隔内不发
        assertFalse(FileJobNotificationRules.shouldPostZipNotification(1000L, 1499L, 500L))
        // 恰满间隔发
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(1000L, 1500L, 500L))
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(1000L, 99999L, 500L))
        // interval=0 时恒发(last>0 且 now-last>=0)
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(1000L, 1000L, 0L))
        // 负数钳制: last=-5 归一0 视为首发; interval=-1 归一0
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(-5L, 100L, 500L))
        assertTrue(FileJobNotificationRules.shouldPostZipNotification(1000L, 1000L, -1L))
        assertEquals(500L, FileJobNotificationRules.ZIP_NOTIFICATION_INTERVAL_MILLIS)
    }

    @Test fun scaledProgressSmallUnchanged() {
        assertEquals(Pair(100, 40), FileJobNotificationRules.scaledProgress(100L, 40L))
        assertEquals(Pair(0, 0), FileJobNotificationRules.scaledProgress(0L, 0L))
        assertEquals(Pair(7, 7), FileJobNotificationRules.scaledProgress(7L, 7L))
        // transferred 超 total 钳到 total
        assertEquals(Pair(10, 10), FileJobNotificationRules.scaledProgress(10L, 25L))
        // 负数钳制
        assertEquals(Pair(10, 0), FileJobNotificationRules.scaledProgress(10L, -3L))
        assertEquals(Pair(0, 0), FileJobNotificationRules.scaledProgress(-5L, 3L))
    }

    @Test fun scaledProgressLargeHalves() {
        // 3GB=3221225472, 除2一次=1610612736 <= Int.MAX(2147483647)
        // transferred 1.5GB=1610612736, 除2一次=805306368
        assertEquals(
            Pair(1610612736, 805306368),
            FileJobNotificationRules.scaledProgress(3221225472L, 1610612736L)
        )
        // 边界: 恰 Int.MAX 不缩放
        assertEquals(
            Pair(Int.MAX_VALUE, Int.MAX_VALUE),
            FileJobNotificationRules.scaledProgress(2147483647L, 2147483647L)
        )
        // Int.MAX+1 缩一次: 2147483648/2=1073741824; transferred 2147483648/2=1073741824
        assertEquals(
            Pair(1073741824, 1073741824),
            FileJobNotificationRules.scaledProgress(2147483648L, 2147483648L)
        )
        // 中途不顶满: 2.5GB 总量已过半时进度应小于 max
        val scaled = FileJobNotificationRules.scaledProgress(2684354560L, 1342177280L)
        assertEquals(Pair(1342177280, 671088640), scaled)
        assertTrue(scaled.second < scaled.first)
    }

    @Test fun structuredFeedbackDetection() {
        assertTrue(FileJobNotificationRules.isStructuredFeedback("文件任务失败，请稍后重试"))
        assertTrue(FileJobNotificationRules.isStructuredFeedback("删除“a.txt”失败：没有权限"))
        // 裸异常串不含失败二字 -> 非结构化
        assertFalse(FileJobNotificationRules.isStructuredFeedback("java.io.IOException: No space left on device"))
        assertFalse(FileJobNotificationRules.isStructuredFeedback(null))
        assertFalse(FileJobNotificationRules.isStructuredFeedback(""))
    }
}
