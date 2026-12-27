package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch102LoadFeedbackTest {

    @Test fun fractionRules() {
        assertNull(LoadFeedback.fraction(0L, 0L))
        assertNull(LoadFeedback.fraction(0L, 100L))
        assertNull(LoadFeedback.fraction(5L, 0L))
        assertNull(LoadFeedback.fraction(-1L, 100L))
        assertEquals(0.5f, LoadFeedback.fraction(50L, 100L)!!, 0.0001f)
        assertEquals(1f, LoadFeedback.fraction(150L, 100L)!!, 0.0001f)
        assertEquals(0.25f, LoadFeedback.fraction(1L, 4L)!!, 0.0001f)
        assertFalse(LoadFeedback.isDeterminate(0L, 10L))
        assertTrue(LoadFeedback.isDeterminate(1L, 10L))
    }

    @Test fun cancelRules() {
        assertTrue(LoadFeedback.cancelEnabled(true, false))
        assertFalse(LoadFeedback.cancelEnabled(true, true))
        assertFalse(LoadFeedback.cancelEnabled(false, false))
        assertEquals("取消", LoadFeedback.cancelLabel(false))
        assertEquals("正在取消…", LoadFeedback.cancelLabel(true))
    }

    @Test fun placeholderAndPreviewLabels() {
        assertEquals("漫", LoadFeedback.placeholderLabel(MediaLibrary.TYPE_MANGA))
        assertEquals("PDF", LoadFeedback.placeholderLabel(MediaLibrary.TYPE_PDF))
        assertEquals("视频", LoadFeedback.placeholderLabel(MediaLibrary.TYPE_VIDEO))
        assertEquals("媒体", LoadFeedback.placeholderLabel(MediaLibrary.TYPE_NOVEL))
        assertEquals("媒体", LoadFeedback.placeholderLabel("unknown"))
        assertEquals("无法解密或打开该文件", LoadFeedback.previewStateLabel(true, true))
        assertEquals("无法解密或打开该文件", LoadFeedback.previewStateLabel(true, false))
        assertEquals("正在解码图片…", LoadFeedback.previewStateLabel(false, true))
        assertEquals("正在解密文本…", LoadFeedback.previewStateLabel(false, false))
    }

    @Test fun batchProgressLabelRules() {
        assertEquals("正在删除…", LoadFeedback.batchProgressLabel("正在删除…", 0, 0, ""))
        assertEquals("已删除 2/5 项 · a.txt", LoadFeedback.batchProgressLabel("已删除", 2, 5, "a.txt"))
        assertEquals("已导出 3/4 项", LoadFeedback.batchProgressLabel("已导出", 3, 4, "  "))
    }
}
