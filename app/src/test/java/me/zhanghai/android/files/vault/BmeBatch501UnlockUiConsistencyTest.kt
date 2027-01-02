package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第501批：保险箱解锁界面与自动上锁提示 UI 联动一致性纯逻辑（无 Android 依赖，手工核算）。
// 1) 节流门控：节流剩余>0 时 canSubmitUnlock501=false 即使有输入（与 VaultManager.unlock 闸同口径）；
//    忙碌/在途/空码同样不可提交；无节流且三闸放行才可提交。
// 2) 按钮无障碍：节流期报等待秒数、忙碌报正在解锁、空码报请输入暗码、可提交报可点击。
// 3) 标题去重：曾解锁后自动上锁标题=保险箱已自动上锁（下方不再另起重复行，接线侧去掉）；冷启动标题=保险箱已上锁。
// 4) 清框门控：节流倒计时刷新不清框（tick=true），真实失败结算（tick=false+有错误）才清；无错误不清。
// 5) 错误槽占位行数=1（无错误时等高占位防布局跳动）。
// 既有口径锁死：节流文案只报秒数、错误行省略 40 字、剩余自由次数追加条件、锁定 Toast 三闸不变。
class BmeBatch501UnlockUiConsistencyTest {

    @Test fun submitGate501() {
        // 手工核算：空码不可、忙碌不可、在途不可、节流 5 秒不可（有输入亦然）、节流 1 秒不可；
        // 节流 0 且非空非忙碌非在途可提交；负剩余钳后可提交。
        assertFalse(PasscodeInputRules.canSubmitUnlock501(true, false, false, 0L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, true, false, 0L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, true, 0L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, false, 5L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, false, 1L))
        assertTrue(PasscodeInputRules.canSubmitUnlock501(false, false, false, 0L))
        assertTrue(PasscodeInputRules.canSubmitUnlock501(false, false, false, -3L))
    }

    @Test fun buttonState501() {
        // 手工核算：忙碌优先正在解锁；在途同；节流报等待秒数原样；空码报请输入暗码；余可点击。
        assertEquals("正在解锁", PasscodeInputRules.unlockButtonState501(false, true, false, 5L))
        assertEquals("正在解锁", PasscodeInputRules.unlockButtonState501(false, false, true, 0L))
        assertEquals("请等待 42 秒后重试", PasscodeInputRules.unlockButtonState501(false, false, false, 42L))
        assertEquals("请等待 1 秒后重试", PasscodeInputRules.unlockButtonState501(true, false, false, 1L))
        assertEquals("请输入暗码", PasscodeInputRules.unlockButtonState501(true, false, false, 0L))
        assertEquals("可点击", PasscodeInputRules.unlockButtonState501(false, false, false, 0L))
    }

    @Test fun lockedTitle501Dedup() {
        // 手工核算：曾解锁会话标题报已自动上锁，冷启动/手动退出只报已上锁；二者互斥不双显（接线侧标题唯一行）。
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedTitle501(true))
        assertEquals("保险箱已上锁", PasscodeInputRules.lockedTitle501(false))
        // 既有锁定行逻辑保留兼容（接线不再渲染该行，仅纯逻辑口径锁死）
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedNoticeLine420(true, true))
        assertEquals("", PasscodeInputRules.lockedNoticeLine420(false, true))
        assertEquals("保险箱已自动上锁", PasscodeInputRules.lockedToastText420(true, true, true))
        assertEquals("", PasscodeInputRules.lockedToastText420(true, false, true))
    }

    @Test fun clearPasscodeGate501() {
        // 手工核算：节流刷新（tick=true）有错误也不清框；真实结算（tick=false）有错误清框；无错误不清。
        assertFalse(PasscodeInputRules.shouldClearPasscodeOnError501(true, true))
        assertTrue(PasscodeInputRules.shouldClearPasscodeOnError501(false, true))
        assertFalse(PasscodeInputRules.shouldClearPasscodeOnError501(true, false))
        assertFalse(PasscodeInputRules.shouldClearPasscodeOnError501(false, false))
    }

    @Test fun errorSlotAndExistingLines501() {
        // 手工核算：错误槽占位 1 行；节流文案只报秒数（负值钳 0）；错误省略 40 字加省略号；
        // 自由期剩余追加（失败 1 次、免费 3 次剩 2 次）；节流句不再拼暗码不正确。
        assertEquals(1, PasscodeInputRules.errorSlotReservedLines501())
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.tooManyAttemptsLine(-5L))
        assertEquals("尝试次数过多，请 7 秒后再试", PasscodeInputRules.tooManyAttemptsLine(7L))
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.appendFreeAttempts386("暗码不正确", 1, 3))
        assertEquals("尝试次数过多，请 3 秒后再试", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 3L))
        assertTrue(PasscodeInputRules.errorEllipsisText423("错".repeat(41)).endsWith("…"))
        assertEquals(41, PasscodeInputRules.errorEllipsisText423("错".repeat(41)).length)
    }
}
