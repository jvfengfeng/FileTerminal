package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch157StorageAccessTest {

    @Test fun promptAgainStopsAfterFirst() {
        // 上限 1：0 次可弹，1 次后不再弹；永久关闭恒 false；负数按 0 计
        assertTrue(StorageAccessRules.shouldPromptAgain(0, false))
        assertFalse(StorageAccessRules.shouldPromptAgain(1, false))
        assertFalse(StorageAccessRules.shouldPromptAgain(2, false))
        assertFalse(StorageAccessRules.shouldPromptAgain(0, true))
        assertTrue(StorageAccessRules.shouldPromptAgain(-3, false))
        assertEquals(1, StorageAccessRules.MAX_PROMPTS_PER_SESSION)
    }

    @Test fun clampPromptCountBounds() {
        assertEquals(0, StorageAccessRules.clampPromptCount(-1))
        assertEquals(0, StorageAccessRules.clampPromptCount(0))
        assertEquals(1, StorageAccessRules.clampPromptCount(1))
        assertEquals(1, StorageAccessRules.clampPromptCount(99))
    }

    @Test fun grantLostOnlyWhenSavedButNotPersisted() {
        assertTrue(StorageAccessRules.isGrantLost(true, false))
        assertFalse(StorageAccessRules.isGrantLost(true, true))
        assertFalse(StorageAccessRules.isGrantLost(false, false))
        assertFalse(StorageAccessRules.isGrantLost(false, true))
    }

    @Test fun lostGrantHintText() {
        assertEquals("该存储的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint(null))
        assertEquals("该存储的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint("  "))
        assertEquals("“SD卡”的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint(" SD卡 "))
    }

    @Test fun restrictedAndroidDirDetectsOthersNotOwn() {
        val pkg = "com.files.explorer"
        // 他应用 data 路径受限
        assertTrue(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/data/com.tencent.mm/MicroMsg", pkg))
        assertTrue(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/obb/com.example.game", pkg))
        // 本应用子路径不受限
        assertFalse(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/data/com.files.explorer/files", pkg))
        assertFalse(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/obb/com.files.explorer", pkg))
        // 普通目录与空值不受限
        assertFalse(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Download/report", pkg))
        assertFalse(StorageAccessRules.isRestrictedAndroidDir("", pkg))
        assertFalse(StorageAccessRules.isRestrictedAndroidDir(null, pkg))
        // 无包名时受限目录仍判受限（仅子串命中）
        assertTrue(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/data/com.tencent.mm", null))
        assertTrue(StorageAccessRules.isRestrictedAndroidDir("/sdcard/Android/data/com.tencent.mm", ""))
    }

    @Test fun restrictedHintOnlyForRestricted() {
        val pkg = "com.files.explorer"
        assertEquals(
            "该目录受系统分区存储限制，只能访问本应用自己的子目录，请用系统文件选择器重新授权或改用其他目录",
            StorageAccessRules.restrictedHint("/storage/emulated/0/Android/data/com.tencent.mm", pkg)
        )
        assertNull(StorageAccessRules.restrictedHint("/sdcard/Download", pkg))
        assertNull(StorageAccessRules.restrictedHint("/sdcard/Android/data/com.files.explorer/x", pkg))
    }

    @Test fun partialMediaOnlyStrictlyBetween() {
        assertTrue(StorageAccessRules.isPartialMedia(3, 10))
        assertFalse(StorageAccessRules.isPartialMedia(0, 10))
        assertFalse(StorageAccessRules.isPartialMedia(10, 10))
        assertFalse(StorageAccessRules.isPartialMedia(5, 0))
        assertTrue(StorageAccessRules.isPartialMedia(1, 2))
        assertFalse(StorageAccessRules.isPartialMedia(-1, 10))
        assertFalse(StorageAccessRules.isPartialMedia(9, -5))
    }
}
