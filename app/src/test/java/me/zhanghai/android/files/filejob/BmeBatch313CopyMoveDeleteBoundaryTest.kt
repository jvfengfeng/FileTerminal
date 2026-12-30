package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第313批：手工复算错误弹窗中止判定与批量跳过汇总钳制，与新增纯逻辑逐字对账
class BmeBatch313CopyMoveDeleteBoundaryTest {

    @Test fun dismissAbortsWholeBatch() {
        // 手工核算：CANCELED 含小写与空白变体判中止，跳过动作 NEGATIVE、重试 POSITIVE 不中止，空与 null 兜底中止，取消全部 CANCEL 不属此口径
        assertTrue(FileJobSpaceRules.shouldAbortOnDismiss("CANCELED"))
        assertTrue(FileJobSpaceRules.shouldAbortOnDismiss(" canceled "))
        assertTrue(FileJobSpaceRules.shouldAbortOnDismiss(null))
        assertTrue(FileJobSpaceRules.shouldAbortOnDismiss(""))
        assertFalse(FileJobSpaceRules.shouldAbortOnDismiss("NEGATIVE"))
        assertFalse(FileJobSpaceRules.shouldAbortOnDismiss("POSITIVE"))
        assertFalse(FileJobSpaceRules.shouldAbortOnDismiss("CANCEL"))
    }

    @Test fun skippedCountClamped() {
        // 手工核算：账本负数归零、超总量钳到总量、常量与边界原样
        assertEquals(0, FileJobSpaceRules.clampedSkippedCount(-3, 10))
        assertEquals(10, FileJobSpaceRules.clampedSkippedCount(25, 10))
        assertEquals(4, FileJobSpaceRules.clampedSkippedCount(4, 10))
        assertEquals(0, FileJobSpaceRules.clampedSkippedCount(5, 0))
        assertEquals(0, FileJobSpaceRules.clampedSkippedCount(0, 0))
    }

    @Test fun spacePrecheckRegression() {
        // 手工核算回归：第173批空间预检与 FAT32 上限逐值不变
        assertEquals(4294967295L, FileJobSpaceRules.FAT32_MAX_FILE_BYTES)
        assertTrue(FileJobSpaceRules.isSpaceInsufficient(101L, 100L))
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(100L, 100L))
        assertFalse(FileJobSpaceRules.isSpaceInsufficient(100L, -1L))
        assertTrue(FileJobSpaceRules.isFatFileSystem("vfat"))
        assertFalse(FileJobSpaceRules.isFatFileSystem("exfat"))
    }
}
