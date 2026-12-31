package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.storage.StorageVolumeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第342批 抽屉导航与存储概览界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch342DrawerStorageTest {

    @Test fun subtitleCapacityClamped() {
        // 副行容量对：可用钳到总量内、负数归零、总量未知（钳后为零）回 null 隐藏副行
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.subtitleCapacity342(1000L, 400L))
        assertEquals(Pair(1000L, 1000L), StorageVolumeRules.subtitleCapacity342(1000L, 5000L))
        assertEquals(Pair(2000L, 0L), StorageVolumeRules.subtitleCapacity342(2000L, -1L))
        assertEquals(Pair(500L, 0L), StorageVolumeRules.subtitleCapacity342(500L, 0L))
        assertNull(StorageVolumeRules.subtitleCapacity342(0L, 300L))
        assertNull(StorageVolumeRules.subtitleCapacity342(-100L, -50L))
        // 既有容量钳制与去重口径回归不变
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.clampCapacity(1000L, 400L))
        assertEquals(listOf(true, false, true), StorageVolumeRules.dedupKeepFlags(listOf("/a", "/A/", "/b")))
    }

    @Test fun drawerBookmarkTitleKeepsInvalidSuffix() {
        // 有效名：24 字内原样（trim 后），超限截尾 23 字加省略号共 24 字
        assertEquals("我的照片", BookmarkEntryRules.drawerBookmarkTitle342("我的照片", true))
        assertEquals("我的照片", BookmarkEntryRules.drawerBookmarkTitle342("  我的照片  ", true))
        assertEquals("a".repeat(24), BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(24), true))
        assertEquals("a".repeat(23) + "…", BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), true))
        assertEquals("", BookmarkEntryRules.drawerBookmarkTitle342(null, true))
        // 失效名：后缀恒完整保留，总长上限 24 字（名预算 19 字，超限截尾 18 字加省略号）
        assertEquals("我的照片（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("我的照片", false))
        assertEquals("a".repeat(19) + "（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(19), false))
        assertEquals("a".repeat(18) + "…（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(20), false))
        assertEquals("（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("  ", false))
        assertEquals(24, BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), false).length)
        assertTrue(BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), false).endsWith("（已失效）"))
    }

    @Test fun baseLineRegression() {
        // 回归：标准地址标题与路径副行去重口径不变（第248批）
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", "DCIM", 0))
        assertEquals("相片 · DCIM2", BookmarkEntryRules.standardAddressTitle("相片", "DCIM2", 1))
        assertEquals("/storage/emulated/0/DCIM", BookmarkEntryRules.displayPathText("/storage/emulated/0/DCIM/Camera", "Camera"))
    }
}