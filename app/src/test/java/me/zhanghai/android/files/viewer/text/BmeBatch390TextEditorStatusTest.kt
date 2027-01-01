package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch390TextEditorStatusTest {
    @Test fun subtitleStateLine390Cases() {
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", "ready"))
        assertEquals(5, TextEncodingRules.subtitleStateLine390("UTF-8", "ready").length)
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", "success"))
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", null))
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", ""))
        assertEquals("UTF-8 · 正在保存", TextEncodingRules.subtitleStateLine390("UTF-8", "running"))
        assertEquals(12, TextEncodingRules.subtitleStateLine390("UTF-8", "running").length)
        assertEquals("UTF-8 · 保存失败", TextEncodingRules.subtitleStateLine390("UTF-8", "error"))
        assertEquals(12, TextEncodingRules.subtitleStateLine390("UTF-8", "error").length)
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390(null, "ready"))
        assertEquals("GBK · 正在保存", TextEncodingRules.subtitleStateLine390("GBK", "running"))
        assertEquals(10, TextEncodingRules.subtitleStateLine390("GBK", "running").length)
    }
    @Test fun saveButtonStateDescription390Cases() {
        assertEquals("正在保存", TextEncodingRules.saveButtonStateDescription390(false, true))
        assertEquals(4, TextEncodingRules.saveButtonStateDescription390(false, true).length)
        assertEquals("正在保存", TextEncodingRules.saveButtonStateDescription390(true, true))
        assertEquals("可点击", TextEncodingRules.saveButtonStateDescription390(true, false))
        assertEquals(3, TextEncodingRules.saveButtonStateDescription390(true, false).length)
        assertEquals("请稍候", TextEncodingRules.saveButtonStateDescription390(false, false))
        assertEquals(3, TextEncodingRules.saveButtonStateDescription390(false, false).length)
    }
    @Test fun highlightAndEncodingRegression390() {
        assertEquals(255, TextEncodingRules.HIGHLIGHT_ALPHA_390)
        assertTrue(TextEncodingRules.highlightUsesOpaque390())
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("UTF-8"))
        assertEquals("GBK", TextEncodingRules.subtitleLine("GBK"))
        assertTrue(TextEncodingRules.exceedsSaveLimit(1024L * 1024L + 1L))
    }
}
