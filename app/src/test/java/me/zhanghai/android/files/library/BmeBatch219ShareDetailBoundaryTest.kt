package me.zhanghai.android.files.library

import me.zhanghai.android.files.fileproperties.FilePropertiesText
import me.zhanghai.android.files.util.ShareAccessRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第219批：分享与外部打开边界、详情大小饱和累加与打开缓存过期纯逻辑单测（断言手工复算）。 */
class BmeBatch219ShareDetailBoundaryTest {

    @Test fun shareOutcomeAndSelectionRetention() {
        // 启动失败为全失败须保留选择集；启动成功与通配收敛成功均清选，收敛仅附加提示不降级失败
        assertEquals(ShareAccessRules.ShareOutcome.FAILED, ShareAccessRules.outcomeOf(false, "image/*"))
        assertEquals(ShareAccessRules.ShareOutcome.SUCCESS, ShareAccessRules.outcomeOf(true, "image/*"))
        assertEquals(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, ShareAccessRules.outcomeOf(true, "*/*"))
        assertEquals(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, ShareAccessRules.outcomeOf(true, " */* "))
        assertTrue(ShareAccessRules.shouldKeepSelection(ShareAccessRules.ShareOutcome.FAILED))
        assertFalse(ShareAccessRules.shouldKeepSelection(ShareAccessRules.ShareOutcome.SUCCESS))
        assertFalse(ShareAccessRules.shouldKeepSelection(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS))
        assertEquals("分享失败，未找到可打开的应用", ShareAccessRules.shareResultLine(ShareAccessRules.ShareOutcome.FAILED, 3))
        assertEquals("已打开分享（3 个文件，含多种类型）", ShareAccessRules.shareResultLine(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, 3))
    }

    @Test fun folderSizeSaturatingSum() {
        // 饱和累加手工复算：负大小按 0，超上限钳到 Long.MAX_VALUE，恰满不饱和；回绕负数不再被误显 0 B
        assertEquals(0L, FilePropertiesText.saturatingAdd(0L, -5L))
        assertEquals(5L, FilePropertiesText.saturatingAdd(5L, 0L))
        assertEquals(9223372036854775807L, FilePropertiesText.saturatingAdd(Long.MAX_VALUE, 1L))
        assertEquals(9223372036854775807L, FilePropertiesText.saturatingAdd(Long.MAX_VALUE - 1L, 2L))
        assertEquals(9223372036854775807L, FilePropertiesText.sumFolderSizes(listOf(Long.MAX_VALUE, Long.MAX_VALUE)))
        assertEquals(12L, FilePropertiesText.sumFolderSizes(listOf(5L, -1L, 7L)))
        assertEquals("0 B", FilePropertiesText.folderSizeText(FilePropertiesText.sumFolderSizes(listOf(-3L, -2L))))
    }

    @Test fun openCacheExpiryBoundary() {
        // 过期判定手工复算：7 天 = 604800000；恰等于不删、超出 1 毫秒删；未知时间与时钟回拨不删
        val now = 604800000L + 1000L
        assertFalse(CacheUsage.isOpenCacheExpired(1000L, now))
        assertTrue(CacheUsage.isOpenCacheExpired(999L, now))
        assertFalse(CacheUsage.isOpenCacheExpired(0L, now))
        assertFalse(CacheUsage.isOpenCacheExpired(now + 5000L, now))
        assertFalse(CacheUsage.isOpenCacheExpired(-1L, now))
        // 既有通配与授写判定回归锁定（第148批、178批口径不变）
        assertTrue(ShareAccessRules.isWildcardMimeType("*/*"))
        assertFalse(ShareAccessRules.isWildcardMimeType("image/*"))
        assertFalse(ShareAccessRules.shouldGrantWrite(false))
        assertTrue(ShareAccessRules.shouldGrantWrite(true))
    }
}
