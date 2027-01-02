package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第580批：保险箱解锁与暗码输入界面 UI 复查纯逻辑（手工核算）。
// 1) createButtonStateDescription580：创建钮三闸读屏（忙碌四字、不足下限七字、不一致十字、可点击三字）。
// 2) busyIndicatorContentDescription580：创建与解锁两档内嵌忙碌圈讲解名四字。
// 3) unlockFieldPlain580：解锁字段显隐两档。
// 既有回归：501 解锁钮四闸、556 实时秒数与整行读屏、530 改密状态、423 截断与种类。
class BmeBatch580VaultUnlockUiTest {

    @Test fun createButtonState580() {
        // 忙碌优先（即使长度与一致均不满足）
        assertEquals("正在创建", PasscodeInputRules.createButtonStateDescription580(false, false, true))
        assertEquals("正在创建", PasscodeInputRules.createButtonStateDescription580(true, true, true))
        // 不足下限优先于不一致（与创建闸长度在前同序）
        assertEquals("暗码至少 6 位", PasscodeInputRules.createButtonStateDescription580(false, false, false))
        assertEquals("暗码至少 6 位", PasscodeInputRules.createButtonStateDescription580(false, true, false))
        // 长度满足但两次不一致
        assertEquals("两次输入的暗码不一致", PasscodeInputRules.createButtonStateDescription580(true, false, false))
        // 全满足可点击
        assertEquals("可点击", PasscodeInputRules.createButtonStateDescription580(true, true, false))
        // 字数手工核算
        assertEquals(4, PasscodeInputRules.createButtonStateDescription580(false, false, true).length)
        assertEquals(7, PasscodeInputRules.createButtonStateDescription580(false, true, false).length)
        assertEquals(10, PasscodeInputRules.createButtonStateDescription580(true, false, false).length)
        assertEquals(3, PasscodeInputRules.createButtonStateDescription580(true, true, false).length)
    }

    @Test fun busyIndicator580() {
        assertEquals("正在创建", PasscodeInputRules.busyIndicatorContentDescription580(true))
        assertEquals("正在解锁", PasscodeInputRules.busyIndicatorContentDescription580(false))
        assertEquals(4, PasscodeInputRules.busyIndicatorContentDescription580(true).length)
        assertEquals(4, PasscodeInputRules.busyIndicatorContentDescription580(false).length)
    }

    @Test fun unlockFieldPlain580() {
        assertTrue(PasscodeInputRules.unlockFieldPlain580(true))
        assertFalse(PasscodeInputRules.unlockFieldPlain580(false))
    }

    @Test fun regression501_556_530_423() {
        // 501：解锁钮状态四档不变（节流优先于空码）
        assertEquals("请等待 9 秒后重试", PasscodeInputRules.unlockButtonState501(true, false, false, 9L))
        assertEquals("请输入暗码", PasscodeInputRules.unlockButtonState501(true, false, false, 0L))
        assertEquals("可点击", PasscodeInputRules.unlockButtonState501(false, false, false, 0L))
        assertFalse(PasscodeInputRules.canSubmitUnlock501(false, false, false, 5L))
        assertTrue(PasscodeInputRules.canSubmitUnlock501(false, false, false, 0L))
        // 556：实时秒数重算 + 整行读屏（创建屏错误行同走此口径）
        assertEquals("尝试次数过多，请 0 秒后再试", PasscodeInputRules.liveErrorLine556("尝试次数过多，请 15 秒后再试", "TOO_MANY_ATTEMPTS", 0L))
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.errorContentDescription556("暗码不正确，还可再试 2 次"))
        assertEquals("", PasscodeInputRules.errorContentDescription556(null))
        // 530：改密状态三闸不变
        assertEquals("两次输入的新暗码不一致", PasscodeChange.changeButtonStateDescription530("old123", "new456", "new457", false))
        assertEquals("可点击", PasscodeChange.changeButtonStateDescription530("old123", "new456", "new456", false))
        // 423：种类与截断不变
        assertEquals("wrong", PasscodeInputRules.errorLineKind423("WRONG_PASSCODE"))
        assertEquals("a".repeat(40) + "…", PasscodeInputRules.errorEllipsisText423("a".repeat(41)))
    }
}
