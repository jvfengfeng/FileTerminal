package me.zhanghai.android.files.storage

import me.zhanghai.android.files.navigation.BookmarkEntryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第515批：存储空间与根目录选择界面纯逻辑（手工核算）。
// 1) 存储列表行名：隐藏行追加（已隐藏）与失效书签行同框，总长 28；可见长名尾截 28。
// 2) 编辑弹窗长路径与 URI：中段省略共 64 字保首尾，与书签编辑 343 同界。
// 既有口径回归：248 同卷去重、342 容量钳制、439 选中态与描述中段省略、255 描述去重、345 失效名截断。
class BmeBatch515StorageRootUiTest {

    @Test fun storageRowNameVisibleTruncates28() {
        assertEquals("内部存储", StorageAccessRules.storageRowName515("内部存储", true))
        assertEquals("内部存储", StorageAccessRules.storageRowName515("  内部存储  ", true))
        assertEquals("a".repeat(28), StorageAccessRules.storageRowName515("a".repeat(28), true))
        assertEquals("a".repeat(27) + '…', StorageAccessRules.storageRowName515("a".repeat(30), true))
        assertEquals("", StorageAccessRules.storageRowName515(null, true))
        assertEquals("", StorageAccessRules.storageRowName515("  ", true))
    }

    @Test fun storageRowNameHiddenSuffixSameFrame() {
        // 后缀 5 字，名预算 23 字（28-5），恰界原样拼
        assertEquals("a".repeat(23) + "（已隐藏）", StorageAccessRules.storageRowName515("a".repeat(23), false))
        assertEquals(28, StorageAccessRules.storageRowName515("a".repeat(23), false).length)
        // 超界：名截 22 字加省略号加后缀共 28，后缀恒完整
        val capped = StorageAccessRules.storageRowName515("a".repeat(30), false)
        assertEquals("a".repeat(22) + "…（已隐藏）", capped)
        assertEquals(28, capped.length)
        assertTrue(capped.endsWith("（已隐藏）"))
        assertEquals("（已隐藏）", StorageAccessRules.storageRowName515("  ", false))
        assertEquals("SD卡（已隐藏）", StorageAccessRules.storageRowName515("SD卡", false))
    }

    @Test fun storageEditPathMiddleEllipsis64() {
        assertEquals("", StorageAccessRules.storageEditPathText515(null))
        assertEquals("/a/b", StorageAccessRules.storageEditPathText515("  /a/b  "))
        assertEquals("y".repeat(64), StorageAccessRules.storageEditPathText515("y".repeat(64)))
        // 70 字：head=(64-1)/2=31，tail=32，共 64（与 343 逐值一致）
        assertEquals("y".repeat(31) + '…' + "y".repeat(32), StorageAccessRules.storageEditPathText515("y".repeat(70)))
        // 与书签编辑弹窗同源委托逐值一致
        val long = "/storage/emulated/0/Android/data/com.example.deep.folder/backup"
        assertEquals(BookmarkEntryRules.editPathText343(long), StorageAccessRules.storageEditPathText515(long))
        assertEquals(64, StorageAccessRules.storageEditPathText515(long).length)
    }

    @Test fun regression248342439255() {
        // 248：同卷去重保留标记
        assertEquals(listOf(true, false, true), StorageVolumeRules.dedupKeepFlags(listOf("/a", "/A/", "/b")))
        // 342：容量钳制与总量未知隐藏
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.subtitleCapacity342(1000L, 400L))
        assertEquals(Pair(1000L, 1000L), StorageVolumeRules.subtitleCapacity342(1000L, 5000L))
        // 439：抽屉根选中段边界与描述去重加中段省略
        assertTrue(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM", "/storage/emulated/0", true))
        assertEquals("", StorageAccessRules.storageRowDescription439("same", "same"))
        // 255/345：描述同名隐藏与授权失效名 24 字截尾
        assertEquals("", StorageAccessRules.storageRowDescription("n", "n"))
        assertEquals("a".repeat(23) + '…', StorageAccessRules.lostGrantDisplayName345("a".repeat(30)))
    }
}