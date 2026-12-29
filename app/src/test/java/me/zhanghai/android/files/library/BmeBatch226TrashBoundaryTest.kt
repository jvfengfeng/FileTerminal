package me.zhanghai.android.files.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch226TrashBoundaryTest {

    @Test fun restoreParentBlockedMatrix() {
        assertFalse(TrashRules.restoreParentBlocked(parentExists = false, parentIsDirectory = false))
        assertFalse(TrashRules.restoreParentBlocked(parentExists = true, parentIsDirectory = true))
        assertTrue(TrashRules.restoreParentBlocked(parentExists = true, parentIsDirectory = false))
    }

    @Test fun discardRestoreRemnantOnlyWhenCopyIncomplete() {
        assertTrue(TrashRules.shouldDiscardRestoreRemnant(copyCompleted = false))
        assertFalse(TrashRules.shouldDiscardRestoreRemnant(copyCompleted = true))
    }

    @Test fun committedCopySurvivesInterrupt() {
        assertTrue(TrashRules.shouldDiscardPartialCopy(interrupted = true, completed = false))
        assertFalse(TrashRules.shouldDiscardPartialCopy(interrupted = true, completed = true))
        assertFalse(TrashRules.shouldDiscardPartialCopy(interrupted = false, completed = false))
    }
}
