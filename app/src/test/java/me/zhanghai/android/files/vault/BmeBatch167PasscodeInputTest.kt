package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch167PasscodeInputTest {

    @Test fun singleCharAndDeletionAccepted() {
        assertTrue(PasscodeInputRules.acceptsChange("", "6")) // 首字输入
        assertTrue(PasscodeInputRules.acceptsChange("12345", "123456")) // 逐字追加
        assertTrue(PasscodeInputRules.acceptsChange("123456", "12345")) // 删除放行
        assertTrue(PasscodeInputRules.acceptsChange("123456", "")) // 全删放行
        assertTrue(PasscodeInputRules.acceptsChange("123456", "123456")) // 无变化放行
    }

    @Test fun pasteAndAutofillRejected() {
        assertFalse(PasscodeInputRules.acceptsChange("", "123456")) // 整段粘贴拒绝
        assertFalse(PasscodeInputRules.acceptsChange("12", "123456")) // 尾部粘贴4字符拒绝
        assertFalse(PasscodeInputRules.acceptsChange("12345", "1234567")) // 一次加2拒绝
    }

    @Test fun throttleFallbackKeepsCounts() {
        val kept = PasscodeInputRules.throttleFallbackOnParseFailure(7, 999_000L, 888_000L)
        assertEquals(7, kept.first)
        assertEquals(999_000L, kept.second)
        assertEquals(888_000L, kept.third)
        val clamped = PasscodeInputRules.throttleFallbackOnParseFailure(-3, -1L, -5L)
        assertEquals(0, clamped.first)
        assertEquals(0L, clamped.second)
        assertEquals(0L, clamped.third)
    }

    @Test fun passcodeMinUnchanged() {
        assertEquals(6, PasscodeChange.MIN_LENGTH) // 暗码下限6位不改（本批硬约束）
        assertFalse(PasscodeChange.isValidNew("12345"))
        assertTrue(PasscodeChange.isValidNew("123456"))
    }
}
