package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B419 grid description and type badge pure logic tests. Expected values hand-computed from implementation. */
class BmeBatch419GridBadgeTest {

    @Test fun gridDescriptionNormalFileJoinsTimeAndSize() {
        assertEquals("2024-01-02 \u00b7 1.2 MB", FileItemDescription.gridDescription419(false, false, false, "2024-01-02", "1.2 MB", " \u00b7 "))
        assertEquals("1.2 MB", FileItemDescription.gridDescription419(false, false, false, "", "1.2 MB", " \u00b7 "))
        assertEquals("2024-01-02", FileItemDescription.gridDescription419(false, false, false, "2024-01-02", "  ", " \u00b7 "))
        assertEquals("", FileItemDescription.gridDescription419(false, false, false, "", "", " \u00b7 "))
    }

    @Test fun gridDescriptionDirectoryAndArchive() {
        assertEquals("", FileItemDescription.gridDescription419(true, false, false, "2024-01-02", "1.2 MB", " \u00b7 "))
        assertEquals("", FileItemDescription.gridDescription419(true, true, false, "2024-01-02", "1.2 MB", " \u00b7 "))
        assertEquals("\u52a0\u5bc6", FileItemDescription.gridDescription419(true, true, true, "2024-01-02", "1.2 MB", " \u00b7 "))
        assertEquals("2024-01-02 \u00b7 1.2 MB \u00b7 \u52a0\u5bc6", FileItemDescription.gridDescription419(false, true, true, "2024-01-02", "1.2 MB", " \u00b7 "))
        assertEquals("\u52a0\u5bc6", FileItemDescription.gridDescription419(false, true, true, "", "", " \u00b7 "))
        assertEquals("2024-01-02 \u00b7 1.2 MB", FileItemDescription.gridDescription419(false, true, false, "2024-01-02", "1.2 MB", " \u00b7 "))
    }

    @Test fun typeBadgeVisibilityMatrix() {
        assertFalse(FileItemDescription.shouldShowTypeBadge419(true, true, true, false, false))
        assertTrue(FileItemDescription.shouldShowTypeBadge419(false, false, true, false, true))
        assertTrue(FileItemDescription.shouldShowTypeBadge419(false, false, true, false, false))
        assertFalse(FileItemDescription.shouldShowTypeBadge419(false, true, false, false, true))
        assertTrue(FileItemDescription.shouldShowTypeBadge419(false, true, false, false, false))
        assertTrue(FileItemDescription.shouldShowTypeBadge419(false, false, false, true, false))
        assertFalse(FileItemDescription.shouldShowTypeBadge419(false, false, false, false, false))
    }

    @Test fun typeBadgeDrawableKindPriority() {
        assertEquals("video", FileItemDescription.typeBadgeDrawable419(true, true, true))
        assertEquals("image", FileItemDescription.typeBadgeDrawable419(false, true, true))
        assertEquals("audio", FileItemDescription.typeBadgeDrawable419(false, false, true))
        assertEquals("", FileItemDescription.typeBadgeDrawable419(false, false, false))
    }

    @Test fun gridDescriptionRowKind() {
        assertEquals("list", FileItemDescription.gridDescriptionRowKind419(false, true))
        assertEquals("list", FileItemDescription.gridDescriptionRowKind419(false, false))
        assertEquals("gridEmpty", FileItemDescription.gridDescriptionRowKind419(true, true))
        assertEquals("gridFilled", FileItemDescription.gridDescriptionRowKind419(true, false))
        assertEquals("加密", FileItemDescription.directoryEncryptedText419(true))
        assertEquals("", FileItemDescription.directoryEncryptedText419(false))
    }

    @Test fun regression106JoinStillWorks() {
        assertEquals("a \u00b7 b", FileItemDescription.join(listOf(" a ", " b "), " \u00b7 "))
        assertEquals("", FileItemDescription.join(listOf("", "  "), " \u00b7 "))
    }
}
