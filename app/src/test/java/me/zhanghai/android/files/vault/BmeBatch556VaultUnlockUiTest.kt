package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第556批：保险箱解锁界面 UI 复查纯逻辑（手工核算）。
// 1) liveErrorLine556：节流错误行以实时剩余重算（结算冻结旧秒数与按钮状态描述打架），非节流原样。
// 2) errorContentDescription556：错误行完整读屏（未截断整行，控制字符折空格，空回空）。
// 既有口径回归：423 错误种类/截断/单调钟、501 节流提交闸与按钮状态与清框、386 自由次数追加、530 改密提交门、167 粘贴拒绝。
class BmeBatch556VaultUnlockUiTest {

    @Test fun liveErrorLine556() {
        // 节流：入参为结算瞬间冻结的旧秒数（15 秒），实时剩余 9 秒 -> 错误行与按钮状态描述同源只报 9 秒
        assertEquals("尝试次数过多，请 9 秒后再试", PasscodeInputRules.liveErrorLine556("尝试次数过多，请 15 秒后再试", "TOO_MANY_ATTEMPTS", 9L))
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.liveErrorLine556("尝试次数过多，请 15 秒后再试", "TOO_MANY_ATTEMPTS", 0L))
        // 实时剩余负值钳 0（与 tooManyAttemptsLine 同源，不出现负秒）
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.liveErrorLine556("尝试次数过多，请 15 秒后再试", "TOO_MANY_ATTEMPTS", -3L))
        // 非节流错误原样（wrong/fatal/NONE 不重算，含剩余次数尾巴不丢）
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.liveErrorLine556("暗码不正确，还可再试 2 次", "WRONG_PASSCODE", 9L))
        assertEquals("保险箱数据损坏或版本不支持", PasscodeInputRules.liveErrorLine556("保险箱数据损坏或版本不支持", "CORRUPTED", 9L))
        // 无错误原样回空（不凭实时剩余伪造错误行）
        assertEquals("", PasscodeInputRules.liveErrorLine556(null, "TOO_MANY_ATTEMPTS", 9L))
        assertEquals("", PasscodeInputRules.liveErrorLine556("", "TOO_MANY_ATTEMPTS", 9L))
        assertEquals("   ", PasscodeInputRules.liveErrorLine556("   ", "TOO_MANY_ATTEMPTS", 9L))
    }

    @Test fun errorContentDescription556() {
        // 短行原样整行（与可见行一致）
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.errorContentDescription556("暗码不正确，还可再试 2 次"))
        // 长行读屏恢复全名（可见行仍走 423 截断 40 字，此处只验读屏串不截断）
        val longError = "尝试次数过多，请 " + "9".repeat(50) + " 秒后再试"
        assertEquals(longError, PasscodeInputRules.errorContentDescription556(longError))
        assertTrue(PasscodeInputRules.errorContentDescription556(longError).length > 40)
        // 空/空白回空不伪造
        assertEquals("", PasscodeInputRules.errorContentDescription556(null))
        assertEquals("", PasscodeInputRules.errorContentDescription556(""))
        assertEquals("", PasscodeInputRules.errorContentDescription556("   "))
        // 控制字符折为单行空格（与 shareTitle 口径同源，读屏不跨行）
        assertEquals("a b", PasscodeInputRules.errorContentDescription556("a\nb"))
        // 首尾空白 trim
        assertEquals("暗码不正确", PasscodeInputRules.errorContentDescription556("  暗码不正确  "))
    }

    @Test fun regression423_501_386_530_167() {
        // 423：错误种类与 40 字截断不变
        assertEquals("throttle", PasscodeInputRules.errorLineKind423("TOO_MANY_ATTEMPTS"))
        assertEquals("wrong", PasscodeInputRules.errorLineKind423("WRONG_PASSCODE"))
        assertEquals("fatal", PasscodeInputRules.errorLineKind423("CORRUPTED"))
        assertEquals("a".repeat(40) + "…", PasscodeInputRules.errorEllipsisText423("a".repeat(41)))
        assertTrue(PasscodeInputRules.throttleTicking423("x", "TOO_MANY_ATTEMPTS", 5L))
        assertFalse(PasscodeInputRules.throttleTicking423("x", "TOO_MANY_ATTEMPTS", 0L))
        // 501：节流提交闸与按钮状态（556 实时秒数与 501 状态描述同源 VaultManager.unlockRemainingSeconds）
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, false, 5L))
        assertTrue(PasscodeInputRules.canSubmitUnlock501(false, false, false, 0L))
        assertEquals("请等待 9 秒后重试", PasscodeInputRules.unlockButtonState501(false, false, false, 9L))
        assertEquals("正在解锁", PasscodeInputRules.unlockButtonState501(false, true, false, 5L))
        assertEquals("请输入暗码", PasscodeInputRules.unlockButtonState501(true, false, false, 0L))
        assertFalse(PasscodeInputRules.shouldClearPasscodeOnError501(true, true))
        assertTrue(PasscodeInputRules.shouldClearPasscodeOnError501(false, true))
        assertEquals(1, PasscodeInputRules.errorSlotReservedLines501())
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedTitle501(true))
        assertEquals("保险箱已上锁", PasscodeInputRules.lockedTitle501(false))
        // 386：自由期剩余追加与说明行不变
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.appendFreeAttempts386("暗码不正确", 1, 3))
        assertEquals("输入暗码解锁保险箱。", PasscodeInputRules.unlockIntroLine386())
        // 530：改密提交门（新码长度下限）不变——本批不碰改密面，仅锁回归
        assertFalse(PasscodeChange.canSubmitChange530("旧码旧码", "12345", "12345"))
        assertTrue(PasscodeChange.canSubmitChange530("旧码旧码", "123456", "123456"))
        // 167：粘贴/填充拒绝口径不变（增量>1 拒绝、删改放行）
        assertFalse(PasscodeInputRules.acceptsChange("ab", "abcd"))
        assertTrue(PasscodeInputRules.acceptsChange("ab", "abc"))
        assertTrue(PasscodeInputRules.acceptsChange("abc", "ab"))
    }
}
