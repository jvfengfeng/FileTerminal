package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch410ScanProgressUiTest {
    @Test fun scanProgressLine410() {
        assertEquals("正在查找小说文件… 已扫描 0 个目录，找到 0 项", DialogText.scanProgressLine410("小说", 0, 0))
        assertEquals("正在查找漫画文件… 已扫描 150 个目录，找到 12 项", DialogText.scanProgressLine410("漫画", 150, 12))
        // 负值钳零与标签空白修剪
        assertEquals("正在查找视频文件… 已扫描 0 个目录，找到 0 项", DialogText.scanProgressLine410(" 视频 ", -5, -1))
        assertEquals("正在查找文件… 已扫描 3 个目录，找到 1 项", DialogText.scanProgressLine410("", 3, 1))
    }
    @Test fun scanCancelledLine410() {
        assertEquals("已取消，显示部分结果", DialogText.scanCancelledLine410(true))
        assertEquals("", DialogText.scanCancelledLine410(false))
    }
    @Test fun shouldShowRescan410() {
        assertTrue(DialogText.shouldShowRescan410(true, false))
        assertFalse(DialogText.shouldShowRescan410(false, false))
        // 扫描中不显重新扫描（此时有取消扫描钮，两钮不同时在场）
        assertFalse(DialogText.shouldShowRescan410(true, true))
        assertFalse(DialogText.shouldShowRescan410(false, true))
    }
    @Test fun scanProgressThrottleRegression() {
        // 既有节流口径回归：第50目录倍数才报告中途进度，0 为首批强制，取消不报
        assertTrue(ScanProgress.shouldReport(0, 0, false, false))
        assertTrue(ScanProgress.shouldReport(50, 3, false, false))
        assertFalse(ScanProgress.shouldReport(49, 3, false, false))
        assertFalse(ScanProgress.shouldReport(50, 3, true, false))
        assertTrue(ScanProgress.shouldReport(1, 0, false, true))
    }
}
