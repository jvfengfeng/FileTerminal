package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.storage.StorageAccessRules
import me.zhanghai.android.files.storage.StorageVolumeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第439批 导航抽屉与存储位置列表 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch439DrawerStorageListTest {

    @Test fun navRootCheckedPrefixBoundary() {
        assertTrue(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0", true))
        assertTrue(StorageVolumeRules.navRootChecked439("/storage/emulated/0", "/storage/emulated/0", true))
        assertTrue(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM", "/storage/emulated/0/DCIM", false))
        assertFalse(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0/DCIM", false))
        assertFalse(StorageVolumeRules.navRootChecked439("/storage/emulated/01", "/storage/emulated/0", true))
        assertTrue(StorageVolumeRules.navRootChecked439("/", "/", true))
        assertFalse(StorageVolumeRules.navRootChecked439("/storage", "/", true))
        assertFalse(StorageVolumeRules.navRootChecked439(null, "/x", true))
        assertFalse(StorageVolumeRules.navRootChecked439("/x", null, true))
        assertFalse(StorageVolumeRules.navRootChecked439("", "", true))
        assertTrue(StorageVolumeRules.navRootChecked439("/STORAGE/EMULATED/0/DCIM/", "/storage/emulated/0", true))
    }

    @Test fun storageRowDescriptionMiddleEllipsis() {
        assertEquals("", StorageAccessRules.storageRowDescription439("same", "same"))
        assertEquals("", StorageAccessRules.storageRowDescription439("n", ""))
        assertEquals("", StorageAccessRules.storageRowDescription439("n", null))
        assertEquals("/storage/emulated/0", StorageAccessRules.storageRowDescription439("n", "/storage/emulated/0"))
        assertEquals("x".repeat(64), StorageAccessRules.storageRowDescription439("n", "x".repeat(64)))
        val capped65 = StorageAccessRules.storageRowDescription439("n", "x".repeat(65))
        assertEquals("x".repeat(32) + "…" + "x".repeat(31), capped65)
        assertEquals(64, capped65.length)
        val longAddr = "/storage/emulated/0/Android/data/com.example.deep.folder"
        assertEquals(56, longAddr.length)
        assertEquals(longAddr, StorageAccessRules.storageRowDescription439("n", longAddr))
        val veryLong = "/storage/emulated/0/" + "a".repeat(30) + "/backup-target-folder"
        val capped = StorageAccessRules.storageRowDescription439("n", veryLong)
        assertEquals(64, capped.length)
        assertTrue(capped.endsWith("backup-target-folder"))
    }

    @Test fun drawerRegressions342And248() {
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.subtitleCapacity342(1000L, 400L))
        assertEquals(Pair(1000L, 1000L), StorageVolumeRules.subtitleCapacity342(1000L, 5000L))
        assertEquals("我的照片（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("我的照片", false))
        assertEquals(listOf(true, false, true), StorageVolumeRules.dedupKeepFlags(listOf("/a", "/A/", "/b")))
        assertEquals("相片 · DCIM2", BookmarkEntryRules.standardAddressTitle("相片", "DCIM2", 1))
    }
}
