package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.PictureInPictureSupport
import me.zhanghai.android.files.vault.PasscodeChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch50Test {

    @Test fun passcodeChangeValidationRules() {
        assertEquals(6, PasscodeChange.MIN_LENGTH)
        assertFalse(PasscodeChange.isValidNew(""))
        assertFalse(PasscodeChange.isValidNew("12345"))
        assertTrue(PasscodeChange.isValidNew("123456"))
        assertTrue(PasscodeChange.isValidNew("abc123"))
        assertNull(PasscodeChange.validateInputs("abc123", "newpass1", "newpass1"))
        assertEquals(PasscodeChange.ChangeFormError.NEW_TOO_SHORT, PasscodeChange.validateInputs("abc123", "12345", "12345"))
        assertEquals(PasscodeChange.ChangeFormError.NEW_TOO_SHORT, PasscodeChange.validateInputs("abc123", "short", "different"))
        assertEquals(PasscodeChange.ChangeFormError.SAME_AS_OLD, PasscodeChange.validateInputs("abc123", "abc123", "abc123"))
        assertEquals(PasscodeChange.ChangeFormError.CONFIRM_MISMATCH, PasscodeChange.validateInputs("abc123", "newpass1", "newpass2"))
    }

    @Test fun pipClampRatioRules() {
        assertEquals(Pair(1920, 1080), PictureInPictureSupport.clampRatio(1920, 1080))
        assertEquals(Pair(16, 9), PictureInPictureSupport.clampRatio(0, 0))
        assertEquals(Pair(454, 1080), PictureInPictureSupport.clampRatio(0, 1080))
        assertEquals(Pair(1080, 452), PictureInPictureSupport.clampRatio(1080, 0))
        assertEquals(Pair(3840, 1607), PictureInPictureSupport.clampRatio(3840, 1080))
        assertEquals(Pair(1080, 1920), PictureInPictureSupport.clampRatio(1080, 1920))
        assertEquals(Pair(1613, 3840), PictureInPictureSupport.clampRatio(1080, 3840))
        assertEquals(Pair(100, 100), PictureInPictureSupport.clampRatio(100, 100))
    }

    @Test fun pipCanEnterRules() {
        assertTrue(PictureInPictureSupport.canEnterPip(26, true, true))
        assertTrue(PictureInPictureSupport.canEnterPip(34, true, true))
        assertFalse(PictureInPictureSupport.canEnterPip(25, true, true))
        assertFalse(PictureInPictureSupport.canEnterPip(21, true, true))
        assertFalse(PictureInPictureSupport.canEnterPip(34, false, true))
        assertFalse(PictureInPictureSupport.canEnterPip(34, true, false))
        assertTrue(PictureInPictureSupport.shouldEnterOnUserLeave(true))
        assertFalse(PictureInPictureSupport.shouldEnterOnUserLeave(false))
    }
}
