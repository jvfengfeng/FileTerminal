package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.library.MediaSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch381MediaCardInfoTest {

    @Test fun sizeAndBadgeLines() {
        assertTrue(MediaCardInfoUi381.sizeLineShown381(0L))
        assertTrue(MediaCardInfoUi381.sizeLineShown381(512L))
        assertTrue(MediaCardInfoUi381.sizeLineShown381(1024L))
        assertFalse(MediaCardInfoUi381.sizeLineShown381(-1L))
        assertFalse(MediaCardInfoUi381.sizeLineShown381(-100L))
        assertEquals("512 B", MediaSize.format(512L))
        assertEquals("1.0 KB", MediaSize.format(1024L))
        assertEquals("", MediaSize.format(-1L))
        assertEquals("保险箱", MediaCardInfoUi381.badgeSide381(true))
        assertEquals("本地", MediaCardInfoUi381.badgeSide381(false))
    }

    @Test fun subtitleComboRegression() {
        assertEquals(3, MediaCardInfoUi381.subtitleLines381(true, 512L, 1700000000000L))
        assertEquals(2, MediaCardInfoUi381.subtitleLines381(false, 512L, 1700000000000L))
        assertEquals(1, MediaCardInfoUi381.subtitleLines381(false, -1L, 1700000000000L))
        assertEquals(0, MediaCardInfoUi381.subtitleLines381(false, -1L, 0L))
        assertEquals(2, MediaCardInfoUi381.subtitleLines381(true, -1L, 1700000000000L))
        assertEquals(6, MediaSize.format(1024L * 1024L * 1024L).length)
        assertEquals("1.0 GB", MediaSize.format(1024L * 1024L * 1024L))
    }
}
