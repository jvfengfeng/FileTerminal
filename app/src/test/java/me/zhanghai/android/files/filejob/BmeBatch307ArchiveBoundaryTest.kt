package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第307批：手工复算单条解压上限、空间复查跨界判定与总超限口径
class BmeBatch307ArchiveBoundaryTest {

    @Test fun singleLimitCapsAtHalfGigabyte() {
        // 手工核算：单条上限 512MiB=536870912，恰等不超、超 1 字节触发、负值不超
        assertEquals(536870912L, ZipArchiveRules.MAX_EXTRACT_SINGLE_BYTES)
        assertFalse(ZipArchiveRules.singleExceedsLimit(0L))
        assertFalse(ZipArchiveRules.singleExceedsLimit(-1L))
        assertFalse(ZipArchiveRules.singleExceedsLimit(536870912L))
        assertTrue(ZipArchiveRules.singleExceedsLimit(536870913L))
        assertTrue(ZipArchiveRules.singleExceedsLimit(4294967296L))
        assertEquals("单个条目解压大小超过上限（512MB），已中止解压", ZipArchiveRules.extractSingleLimitMessage())
    }

    @Test fun spaceCheckFiresAtIntervalBoundaries() {
        // 手工核算：间隔 4MiB=4194304；写入未跨界不查、恰达边界查、边界内累加不重查、跨多界只查一次
        val interval = ZipArchiveRules.SPACE_CHECK_INTERVAL_BYTES
        assertEquals(4194304L, interval)
        assertFalse(ZipArchiveRules.shouldCheckSpace(0L, 0L, interval))
        assertFalse(ZipArchiveRules.shouldCheckSpace(0L, 4194303L, interval))
        assertTrue(ZipArchiveRules.shouldCheckSpace(0L, 4194304L, interval))
        assertFalse(ZipArchiveRules.shouldCheckSpace(4194304L, 4194305L, interval))
        assertFalse(ZipArchiveRules.shouldCheckSpace(4194304L, 8388607L, interval))
        assertTrue(ZipArchiveRules.shouldCheckSpace(4194304L, 8388608L, interval))
        assertTrue(ZipArchiveRules.shouldCheckSpace(0L, 12582912L, interval))
        assertFalse(ZipArchiveRules.shouldCheckSpace(0L, 100L, 0L))
        assertFalse(ZipArchiveRules.shouldCheckSpace(0L, 100L, -5L))
        assertTrue(ZipArchiveRules.shouldCheckSpace(-9L, 4194304L, interval))
    }

    @Test fun totalLimitAndEmptyMessageUnchanged() {
        // 手工核算：总量上限 4GiB 恰满不触发（第139批口径逐值不变），空包文案不变
        assertFalse(ZipArchiveRules.totalExceedsLimit(4294967296L))
        assertTrue(ZipArchiveRules.totalExceedsLimit(4294967297L))
        assertEquals("压缩包为空，没有可解压的条目", ZipArchiveRules.extractEmptyMessage(0, 0, 0))
        assertEquals("解压总大小超过上限（4GB），已中止解压", ZipArchiveRules.extractTotalLimitMessage())
    }
}
