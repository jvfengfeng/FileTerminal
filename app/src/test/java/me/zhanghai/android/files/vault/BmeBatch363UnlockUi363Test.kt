package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch363UnlockUi363Test {

    @Test fun unlockFailureLineSingleSentence() {
        assertEquals("\u5c1d\u8bd5\u6b21\u6570\u8fc7\u591a\uff0c\u8bf7 42 \u79d2\u540e\u518d\u8bd5", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 42L))
        assertEquals("\u5c1d\u8bd5\u6b21\u6570\u8fc7\u591a\uff0c\u8bf7 0 \u79d2\u540e\u518d\u8bd5", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 0L))
        assertEquals("\u5c1d\u8bd5\u6b21\u6570\u8fc7\u591a\uff0c\u8bf7 0 \u79d2\u540e\u518d\u8bd5", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", -3L))
        assertEquals("\u4fdd\u9669\u7bb1\u7248\u672c\u6216\u52a0\u5bc6\u53c2\u6570\u4e0d\u53d7\u652f\u6301", PasscodeInputRules.unlockFailureLine("UNSUPPORTED", 42L))
        assertEquals("\u8bbe\u5907\u53ef\u7528\u5185\u5b58\u4e0d\u8db3\uff0c\u65e0\u6cd5\u89e3\u9501\u4fdd\u9669\u7bb1", PasscodeInputRules.unlockFailureLine("OUT_OF_MEMORY", 42L))
        assertEquals("\u4fdd\u9669\u7bb1\u6570\u636e\u635f\u574f\u6216\u7248\u672c\u4e0d\u652f\u6301", PasscodeInputRules.unlockFailureLine("CORRUPTED", 42L))
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e", PasscodeInputRules.unlockFailureLine("WRONG_PASSCODE", 42L))
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e", PasscodeInputRules.unlockFailureLine("NONE", 42L))
        assertEquals("\u6697\u7801\u4e0d\u6b63\u786e", PasscodeInputRules.unlockFailureLine("", 42L))
    }

    @Test fun submitGateDedup() {
        assertTrue(PasscodeInputRules.shouldSubmitUnlock363(false, false, false))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(true, false, false))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(false, true, false))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(false, false, true))
        assertFalse(PasscodeInputRules.shouldSubmitUnlock363(true, true, true))
    }
}
