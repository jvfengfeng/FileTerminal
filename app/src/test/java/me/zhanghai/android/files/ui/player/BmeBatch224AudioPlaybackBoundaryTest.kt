package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch224AudioPlaybackBoundaryTest {

    @Test fun completedForProgressMatrix() {
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(60000L, 60000L, true))
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(59500L, 60000L, false))
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(59000L, 60000L, false))
        assertFalse(AudioPlaybackGuard.isCompletedForProgress(58999L, 60000L, false))
        assertFalse(AudioPlaybackGuard.isCompletedForProgress(30000L, 60000L, false))
        assertFalse(AudioPlaybackGuard.isCompletedForProgress(30000L, 0L, false))
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(30000L, 0L, true))
        assertFalse(AudioPlaybackGuard.isCompletedForProgress(0L, 0L, false))
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(0L, 1L, false))
    }

    @Test fun longPressSyncsBaseSpeed() {
        val c = LongPressSpeed.Controller(1.0f)
        assertEquals(2.0f, c.onPress(), 0.0001f)
        assertEquals(3.0f, c.onBaseSpeedChanged(3.0f), 0.0001f)
        assertEquals(3.0f, c.onRelease(), 0.0001f)
        assertEquals(1.25f, c.onBaseSpeedChanged(1.25f), 0.0001f)
        assertEquals(2.0f, c.onPress(), 0.0001f)
        assertEquals(1.25f, c.onRelease(), 0.0001f)
    }
}
