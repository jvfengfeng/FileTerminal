package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch268PasscodeUiDedupTest {

    @Test fun tooManyAttemptsLineShowsSecondsOnly() {
        // 手工核算：提示只留等待秒数（钳非负），不再附加失败次数括号（节流计数与审计语义不变）
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.tooManyAttemptsLine(42L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.tooManyAttemptsLine(0L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.tooManyAttemptsLine(-5L))
        assertEquals("尝试次数过多，请 300 秒后再试", PasscodeInputRules.tooManyAttemptsLine(300L))
        assertFalse(PasscodeInputRules.tooManyAttemptsLine(42L).contains("连续失败"))
        assertFalse(PasscodeInputRules.tooManyAttemptsLine(42L).contains("）"))
    }

    @Test fun newPasscodeLabelCarriesNoLengthClause() {
        assertEquals("新暗码", PasscodeInputRules.newPasscodeLabel("新暗码"))
        assertEquals("旧暗码", PasscodeInputRules.newPasscodeLabel("旧暗码"))
        assertEquals("", PasscodeInputRules.newPasscodeLabel(""))
        assertFalse(PasscodeInputRules.newPasscodeLabel("新暗码").contains("至少"))
    }

    @Test fun minLengthAndPasteRulesUnchanged() {
        // 下限 6 位与粘贴拒绝语义复核（本批不改校验与节流逻辑）
        assertEquals(6, PasscodeChange.MIN_LENGTH)
        assertFalse(PasscodeChange.isValidNew("12345"))
        assertTrue(PasscodeChange.isValidNew("123456"))
        assertTrue(PasscodeChange.isValidNew("1234567"))
        assertTrue(PasscodeInputRules.acceptsChange("", "a"))
        assertFalse(PasscodeInputRules.acceptsChange("", "ab"))
        assertTrue(PasscodeInputRules.acceptsChange("abc", "ab"))
    }
}
