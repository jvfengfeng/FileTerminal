package me.zhanghai.android.files.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch110ImeTest {

    @Test fun singleLineActions() {
        // 确认型单行：回车走 CONFIRM；搜索型单行：NONE（实时过滤，回车不重复提交）
        assertEquals(ImeConfirmPolicy.Action.CONFIRM, ImeConfirmPolicy.singleLineAction(false))
        assertEquals(ImeConfirmPolicy.Action.NONE, ImeConfirmPolicy.singleLineAction(true))
        assertEquals(ImeConfirmPolicy.Action.NONE, ImeConfirmPolicy.multiLineAction())
    }

    @Test fun resizeActivities() {
        // 第188批新增 Vault 与 Novel 两项后与 Manifest adjustResize 七项对齐（旧期望 4 已过期，见 CI 317 修复）
        assertTrue(ImeConfirmPolicy.needsResize("MediaLibraryActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PlayerActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("MangaReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PdfReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("VaultActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("NovelReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("TextEditorActivity"))
        assertFalse(ImeConfirmPolicy.needsResize("TrashActivity"))
        assertEquals(7, ImeConfirmPolicy.RESIZE_ACTIVITIES.size)
    }
}
