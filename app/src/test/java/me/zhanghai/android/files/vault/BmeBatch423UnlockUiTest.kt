package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B423 unlock throttle gating, error kind and ellipsis pure logic. Hand computed.
class BmeBatch423UnlockUiTest {

    @Test fun throttleGatingByErrorName() {
        assertTrue(PasscodeInputRules.throttleTicking423("x", "TOO_MANY_ATTEMPTS", 5L))
        assertFalse(PasscodeInputRules.throttleTicking423("x", "WRONG_PASSCODE", 5L))
        assertFalse(PasscodeInputRules.throttleTicking423("x", "TOO_MANY_ATTEMPTS", 0L))
        assertFalse(PasscodeInputRules.throttleTicking423(null, "TOO_MANY_ATTEMPTS", 5L))
        assertFalse(PasscodeInputRules.throttleTicking423("  ", "TOO_MANY_ATTEMPTS", 5L))
        assertFalse(PasscodeInputRules.throttleTicking423("x", "CORRUPTED", 9L))
    }

    @Test fun errorKindMapping() {
        assertEquals("throttle", PasscodeInputRules.errorLineKind423("TOO_MANY_ATTEMPTS"))
        assertEquals("wrong", PasscodeInputRules.errorLineKind423("WRONG_PASSCODE"))
        assertEquals("wrong", PasscodeInputRules.errorLineKind423("NONE"))
        assertEquals("fatal", PasscodeInputRules.errorLineKind423("CORRUPTED"))
        assertEquals("fatal", PasscodeInputRules.errorLineKind423("UNSUPPORTED"))
        assertEquals("fatal", PasscodeInputRules.errorLineKind423("OUT_OF_MEMORY"))
        assertEquals("fatal", PasscodeInputRules.errorLineKind423("SOMETHING"))
    }

    @Test fun correctedFieldGate() {
        assertTrue(PasscodeInputRules.correctedFieldVisible423(true, true))
        assertFalse(PasscodeInputRules.correctedFieldVisible423(true, false))
        assertFalse(PasscodeInputRules.correctedFieldVisible423(false, true))
    }

    @Test fun errorEllipsisBoundaries() {
        assertEquals("", PasscodeInputRules.errorEllipsisText423(null))
        assertEquals("abc", PasscodeInputRules.errorEllipsisText423("  abc  "))
        val at40 = "a".repeat(40)
        assertEquals(at40, PasscodeInputRules.errorEllipsisText423(at40))
        val at41 = "a".repeat(41)
        assertEquals("a".repeat(40) + "…", PasscodeInputRules.errorEllipsisText423(at41))
        assertEquals(41, PasscodeInputRules.errorEllipsisText423(at41).length)
    }

    @Test fun regressionPriorLines() {
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.unlockFailureLine("TOO_MANY_ATTEMPTS", 42L))
        assertEquals("暗码不正确，还可再试 2 次", PasscodeInputRules.appendFreeAttempts386("暗码不正确", 1, 3))
        assertEquals("输入暗码解锁保险箱。", PasscodeInputRules.unlockIntroLine386())
    }

    @Test fun errorTextSizeIndex() {
        assertEquals(0, PasscodeInputRules.errorTextSizeIndex423())
    }
}
