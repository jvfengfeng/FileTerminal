package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B435 image viewer subtitle page clamping and overflow menu order. Hand computed from implementation.
class BmeBatch435ImageInfoMenuUiTest {

    @Test fun subtitlePage435Clamp() {
        assertEquals(1, ImageViewerRules.subtitlePage435(0, 5))
        assertEquals(3, ImageViewerRules.subtitlePage435(2, 5))
        assertEquals(5, ImageViewerRules.subtitlePage435(4, 5))
        assertEquals(5, ImageViewerRules.subtitlePage435(99, 5))
        assertEquals(1, ImageViewerRules.subtitlePage435(-3, 5))
        assertEquals(0, ImageViewerRules.subtitlePage435(0, 1))
        assertEquals(0, ImageViewerRules.subtitlePage435(0, 0))
        assertEquals(0, ImageViewerRules.subtitlePage435(2, -1))
    }

    @Test fun overflowMenuOrder435() {
        val share = 100
        val del = 200
        assertEquals(listOf(share, del), ImageViewerRules.overflowMenuOrder435(share, del))
        assertTrue(ImageViewerRules.isDangerousAction374(ImageViewerRules.overflowMenuOrder435(share, del).last(), del))
        assertFalse(ImageViewerRules.isDangerousAction374(ImageViewerRules.overflowMenuOrder435(share, del).first(), del))
    }

    @Test fun regression418374() {
        assertEquals("1.5 倍", ImageViewerRules.scaleHintText418(1.5f))
        assertEquals("", ImageViewerRules.scaleHintText418(1.0f))
        assertTrue(ImageViewerRules.shouldAllowPagerSwipe418(1.0f))
        assertEquals(listOf(200, 100), ImageViewerRules.sortActions374(listOf(100, 200), 100))
    }
}
