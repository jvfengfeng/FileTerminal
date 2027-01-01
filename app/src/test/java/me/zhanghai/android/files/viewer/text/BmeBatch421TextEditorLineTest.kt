package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B421 line count, unsaved word and subtitle pure logic. Hand computed. */
class BmeBatch421TextEditorLineTest {

    @Test fun lineCountLabel() {
        assertEquals("1 行", TextEncodingRules.lineCountLabel421(1))
        assertEquals("12 行", TextEncodingRules.lineCountLabel421(12))
        assertEquals("1 行", TextEncodingRules.lineCountLabel421(0))
        assertEquals("1 行", TextEncodingRules.lineCountLabel421(-7))
        assertEquals("9999 行", TextEncodingRules.lineCountLabel421(9999))
    }

    @Test fun unsavedWordAndTitleMark() {
        assertEquals("未保存", TextEncodingRules.unsavedWord421(true))
        assertEquals("", TextEncodingRules.unsavedWord421(false))
        assertEquals("*", TextEncodingRules.titleMark421(true))
        assertEquals("", TextEncodingRules.titleMark421(false))
    }

    @Test fun subtitleWithUnsaved() {
        assertEquals("UTF-8 · 未保存", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "ready", true))
        assertEquals("UTF-8", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "ready", false))
        assertEquals("UTF-8 · 正在保存 · 未保存", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "running", true))
        assertEquals("UTF-8 · 保存失败 · 未保存", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "error", true))
        assertEquals("GBK · 正在保存", TextEncodingRules.subtitleWithUnsaved421("GBK", "running", false))
    }

    @Test fun saveSuccessAndVisibility() {
        assertEquals("已保存", TextEncodingRules.saveSuccessToast421())
        assertTrue(TextEncodingRules.lineIndicatorVisible421(true))
        assertFalse(TextEncodingRules.lineIndicatorVisible421(false))
    }

    @Test fun regression390And241() {
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", "ready"))
        assertEquals("UTF-8 · 保存失败", TextEncodingRules.subtitleStateLine390("UTF-8", "error"))
        assertEquals("*a.log", TextEncodingRules.displayTitle("a.log", true))
        assertEquals("a.log", TextEncodingRules.displayTitle("a.log", false))
    }
}
