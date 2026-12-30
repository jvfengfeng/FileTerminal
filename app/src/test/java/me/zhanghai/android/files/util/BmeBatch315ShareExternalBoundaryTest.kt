package me.zhanghai.android.files.util

import me.zhanghai.android.files.ui.ShortcutEntryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第315批：手工复算批量分享截断与外部打开路径校验边界，与新增纯逻辑逐字对账
class BmeBatch315ShareExternalBoundaryTest {

    @Test fun shareTruncateBoundary() {
        // 手工核算：上限 100，99 与 100 不截断，101 截断余 1，250 截断余 150，0 与负数不截断余 0
        assertEquals(100, ShareAccessRules.MAX_SHARE_FILES)
        assertFalse(ShareAccessRules.shouldTruncateShare(99))
        assertFalse(ShareAccessRules.shouldTruncateShare(100))
        assertTrue(ShareAccessRules.shouldTruncateShare(101))
        assertFalse(ShareAccessRules.shouldTruncateShare(0))
        assertEquals(0, ShareAccessRules.shareTruncatedCount(100))
        assertEquals(1, ShareAccessRules.shareTruncatedCount(101))
        assertEquals(150, ShareAccessRules.shareTruncatedCount(250))
        assertEquals(0, ShareAccessRules.shareTruncatedCount(0))
        assertEquals(0, ShareAccessRules.shareTruncatedCount(-5))
        assertEquals("文件过多，已先分享前 100 个，另有 150 个未分享", ShareAccessRules.shareTruncatedLine(250))
    }

    @Test fun externalOpenPathBoundary() {
        // 手工核算：Linux 存活放行，Linux 已删拒绝，归档内部路径不论存活与否放行（走提取打开），
        // 非 Linux 非归档即使存活也拒绝（导出入口不为构造路径铸 URI），空与纯空白拒绝
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", true, false, true))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", false, false, true))
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.zip/b.txt", false, true, false))
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.zip/b.txt", true, true, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("remote:/a.txt", true, false, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget(null, true, false, true))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("   ", true, false, true))
        // 3 参旧口径委托 Linux 路径为真，逐值不变（第190、297批回归）
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", true, false))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.txt", false, false))
        assertTrue(ShortcutEntryRules.shouldOpenExternalTarget("/sdcard/a.zip", false, true))
        assertFalse(ShortcutEntryRules.shouldOpenExternalTarget(null, true, false))
    }

    @Test fun shareGrantRegression() {
        // 既有授写与通配口径回归锁定（第148、219批不变）：查看只读、编辑授写
        assertFalse(ShareAccessRules.shouldGrantWrite(false))
        assertTrue(ShareAccessRules.shouldGrantWrite(true))
        assertTrue(ShareAccessRules.isWildcardMimeType(" */* "))
        assertFalse(ShareAccessRules.isWildcardMimeType("image/png"))
    }
}
