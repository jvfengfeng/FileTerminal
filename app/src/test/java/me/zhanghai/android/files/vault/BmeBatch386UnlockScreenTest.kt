package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch386UnlockScreenTest {

    @Test fun buttonStateDescriptionThreeGates() {
        assertEquals("\u6b63\u5728\u89e3\u9501", PasscodeInputRules.unlockButtonStateDescription386(false, true, false))
        assertEquals("\u6b63\u5728\u89e3\u9501", PasscodeInputRules.unlockButtonStateDescription386(false, false, true))
        assertEquals("\u6b63\u5728\u89e3\u9501", PasscodeInputRules.unlockButtonStateDescription386(true, true, true))
        assertEquals("\u8bf7\u8f93\u5165\u6697\u7801", PasscodeInputRules.unlockButtonStateDescription386(true, false, false))
        assertEquals(5, PasscodeInputRules.unlockButtonStateDescription386(true, false, false).length)
        assertEquals("\u53ef\u70b9\u51fb", PasscodeInputRules.unlockButtonStateDescription386(false, false, false))
        assertEquals(3, PasscodeInputRules.unlockButtonStateDescription386(false, false, false).length)
    }

    @Test fun introAndFreeAttemptsGating() {
        assertEquals("\u8f93\u5165\u6697\u7801\u89e3\u9501\u4fdd\u9669\u7bb1\u3002", PasscodeInputRules.unlockIntroLine386())
        assertEquals(10, PasscodeInputRules.unlockIntroLine386().length)
        // 自由期普通错误句尾追加剩余次数（FREE_FAILURES 3 口径：失败 1 次余 2、失败 2 次余 1）
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e\uff0c\u8fd8\u53ef\u518d\u8bd5 2 \u6b21", PasscodeInputRules.appendFreeAttempts386("\u6697\u7801\u4e0d\u6b63\u786e", 1, 3))
        assertEquals(14, PasscodeInputRules.appendFreeAttempts386("\u6697\u7801\u4e0d\u6b63\u786e", 1, 3).length)
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e\uff0c\u8fd8\u53ef\u518d\u8bd5 1 \u6b21", PasscodeInputRules.appendFreeAttempts386("\u6697\u7801\u4e0d\u6b63\u786e", 2, 3))
        // 节流期与非普通错误句不追加（第363批单句口径不变）
        assertEquals("\u5c1d\u8bd5\u6b21\u6570\u8fc7\u591a\uff0c\u8bf7 42 \u79d2\u540e\u518d\u8bd5", PasscodeInputRules.appendFreeAttempts386(PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 42L), 4, 3))
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e", PasscodeInputRules.appendFreeAttempts386("\u6697\u7801\u4e0d\u6b63\u786e", 3, 3))
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e", PasscodeInputRules.appendFreeAttempts386("\u6697\u7801\u4e0d\u6b63\u786e", -1, 3))
    }

    @Test fun submitAndThrottleRegression() {
        // 既有回归：三闸提交口径与节流文案不变（暗码下限 6 位与退避在 VaultManager 不回退）
        assertTrue(PasscodeInputRules.shouldSubmitUnlock363(false, false, false))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(true, false, false))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(false, true, false))
        assertEquals("\u5c1d\u8bd5\u6b21\u6570\u8fc7\u591a\uff0c\u8bf7 0 \u79d2\u540e\u518d\u8bd5", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", -3L))
    }
}
