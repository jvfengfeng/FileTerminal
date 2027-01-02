package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第530批：保险箱改密界面 UI 复查纯逻辑（手工核算）。
// 1) canSubmitChange530：与 validateInputs 三闸同源（长度→新旧不同→两次一致）。
// 2) newPasscodeTooShortLine530：非空不足下限回长错误行（创建页268同口径）。
// 3) changeButtonStateDescription530：忙碌/三闸首因/可点击读屏（501解锁钮同分工）。
// 既有口径回归：50 三闸、MIN_LENGTH=6下限、167粘贴拦截、268标签去重、275节流句、501解锁钮。
// 注：本项目无独立恢复码面（创建页明示没有找回功能），本批不虚构。
class BmeBatch530VaultChangePasscodeUiTest {

    @Test fun canSubmitChangeGate() {
        // 三闸全过真
        assertTrue(PasscodeChange.canSubmitChange530("old123", "new456", "new456"))
        assertTrue(PasscodeChange.canSubmitChange530("", "new456", "new456")) // 旧空不拦本门（旧错由后端结算）
        // 太短恒假（含空新码）
        assertFalse(PasscodeChange.canSubmitChange530("old123", "", ""))
        assertFalse(PasscodeChange.canSubmitChange530("old123", "12345", "12345"))
        // 新旧相同恒假
        assertFalse(PasscodeChange.canSubmitChange530("abc123", "abc123", "abc123"))
        // 两次不一致恒假
        assertFalse(PasscodeChange.canSubmitChange530("old123", "new456", "new457"))
        assertFalse(PasscodeChange.canSubmitChange530("old123", "new456", ""))
        // 与 validateInputs 逐值同判
        assertEquals(PasscodeChange.validateInputs("o1", "n2", "n2") == null, PasscodeChange.canSubmitChange530("o1", "n2", "n2"))
    }

    @Test fun tooShortLineAndStateDescription() {
        assertEquals("", PasscodeChange.newPasscodeTooShortLine530(""))
        assertEquals("新暗码至少 6 位", PasscodeChange.newPasscodeTooShortLine530("12345"))
        assertEquals("", PasscodeChange.newPasscodeTooShortLine530("123456"))
        assertEquals("", PasscodeChange.newPasscodeTooShortLine530("1234567"))
        // 首因顺序与 validateInputs 同序：太短→相同→不一致
        assertEquals("正在修改", PasscodeChange.changeButtonStateDescription530("old123", "x", "y", true))
        assertEquals("新暗码至少 6 位", PasscodeChange.changeButtonStateDescription530("old123", "123", "999", false))
        assertEquals("新暗码不能与旧暗码相同", PasscodeChange.changeButtonStateDescription530("abc123", "abc123", "zzz999", false))
        assertEquals("两次输入的新暗码不一致", PasscodeChange.changeButtonStateDescription530("old123", "new456", "new457", false))
        assertEquals("可点击", PasscodeChange.changeButtonStateDescription530("old123", "new456", "new456", false))
    }

    @Test fun regression50_167_268_275_501() {
        // 50 三闸与下限逐值不变
        assertEquals(6, PasscodeChange.MIN_LENGTH)
        assertEquals(PasscodeChange.ChangeFormError.NEW_TOO_SHORT, PasscodeChange.validateInputs("old123", "123", "123"))
        assertEquals(PasscodeChange.ChangeFormError.SAME_AS_OLD, PasscodeChange.validateInputs("abc123", "abc123", "abc123"))
        assertEquals(PasscodeChange.ChangeFormError.CONFIRM_MISMATCH, PasscodeChange.validateInputs("old123", "new456", "new457"))
        assertEquals(null, PasscodeChange.validateInputs("old123", "new456", "new456"))
        // 167 粘贴拦截不变（增量>1拒）
        assertTrue(PasscodeInputRules.acceptsChange("ab", "abc"))
        assertTrue(PasscodeInputRules.acceptsChange("abc", "ab"))
        assertFalse(PasscodeInputRules.acceptsChange("ab", "abcd"))
        // 268 标签原样、275 节流秒数口径不变
        assertEquals("新暗码", PasscodeInputRules.newPasscodeLabel("新暗码"))
        assertEquals("尝试次数过多，请 30 秒后再试", PasscodeInputRules.changePasscodeThrottledLine(30L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.changePasscodeThrottledLine(-5L))
        // 501 解锁钮状态与三闸叠加节流闸不变
        assertEquals("可点击", PasscodeInputRules.unlockButtonState501(false, false, false, 0L))
        assertEquals("请输入暗码", PasscodeInputRules.unlockButtonState501(true, false, false, 0L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, false, 5L))
        assertTrue(PasscodeInputRules.canSubmitUnlock501(false, false, false, 0L))
    }
}
