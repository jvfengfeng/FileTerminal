package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch255StorageAccessDedupTest {

    @Test fun failureSubtitleOnlyWhenFilesPresent() {
        // 手工复算：已有文件时保留泛化标记，无文件时错误区已承载详细错误不再双显
        assertTrue(StorageAccessRules.shouldShowGenericFailureSubtitle(true))
        assertFalse(StorageAccessRules.shouldShowGenericFailureSubtitle(false))
        // 既有口径复核：受限提示与授权失效文案不变
        val pkg = "com.files.explorer"
        assertEquals(
            "该目录受系统分区存储限制，只能访问本应用自己的子目录，请用系统文件选择器重新授权或改用其他目录",
            StorageAccessRules.restrictedHint("/storage/emulated/0/Android/data/com.tencent.mm", pkg)
        )
        assertNull(StorageAccessRules.restrictedHint("/sdcard/Download", pkg))
        assertEquals(true, StorageAccessRules.shouldPromptAgain(0, false))
        assertEquals(false, StorageAccessRules.shouldPromptAgain(1, false))
    }

    @Test fun storageRowDescriptionDropsExactDuplicate() {
        assertEquals("", StorageAccessRules.storageRowDescription("content://com.android.externalstorage.documents/tree/primary%3ADownload", "content://com.android.externalstorage.documents/tree/primary%3ADownload"))
        assertEquals("/storage/emulated/0", StorageAccessRules.storageRowDescription("", "/storage/emulated/0"))
        assertEquals("", StorageAccessRules.storageRowDescription("/a", ""))
        assertEquals("", StorageAccessRules.storageRowDescription(null, null))
        assertEquals("", StorageAccessRules.storageRowDescription(" /a ", " /a "))
        assertEquals("/storage/emulated/0", StorageAccessRules.storageRowDescription("SD-card", " /storage/emulated/0 "))
    }
}
