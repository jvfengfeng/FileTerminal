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
        assertTrue(ImeConfirmPolicy.needsResize("MediaLibraryActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PlayerActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("MangaReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PdfReaderActivity"))
        assertFalse(ImeConfirmPolicy.needsResize("TrashActivity"))
        assertEquals(4, ImeConfirmPolicy.RESIZE_ACTIVITIES.size)
    }
}
