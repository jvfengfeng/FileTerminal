package me.zhanghai.android.files.viewer.image

import me.zhanghai.android.files.reader.ImageDecodeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch150ImageViewerTest {

    @Test fun largeImageDecision() {
        assertEquals(104857600L, ImageViewerRules.MAX_BITMAP_SIZE_BYTES)
        assertEquals(4L, ImageViewerRules.BYTES_PER_PIXEL)
        assertEquals(2048, ImageViewerRules.LONG_EDGE_PX)
        assertFalse(ImageViewerRules.shouldUseLargeImageView(30000, 30000, true))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(0, 100, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(100, 0, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(-1, 100, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(1000, 1000, false))
        assertEquals(2147483600L, 23170L * 23170L * 4L)
        assertTrue(ImageViewerRules.shouldUseLargeImageView(23170, 23170, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(5120, 5120, false))
        assertTrue(ImageViewerRules.shouldUseLargeImageView(5121, 5120, false))
        assertTrue(ImageViewerRules.shouldUseLargeImageView(3000, 1000, false))
        assertTrue(ImageViewerRules.shouldUseLargeImageView(1000, 3000, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(4000, 2000, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(2000, 4000, false))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(2000, 100, false))
    }

    @Test fun clampAfterDelete() {
        assertEquals(-1, ImageViewerRules.clampIndexAfterDelete(0, 0))
        assertEquals(-1, ImageViewerRules.clampIndexAfterDelete(3, 0))
        assertEquals(-1, ImageViewerRules.clampIndexAfterDelete(0, -1))
        assertEquals(4, ImageViewerRules.clampIndexAfterDelete(4, 10))
        assertEquals(4, ImageViewerRules.clampIndexAfterDelete(5, 5))
        assertEquals(0, ImageViewerRules.clampIndexAfterDelete(0, 1))
        assertEquals(0, ImageViewerRules.clampIndexAfterDelete(-2, 3))
        assertEquals(2, ImageViewerRules.clampIndexAfterDelete(9, 3))
    }

    @Test fun exifRotation() {
        assertEquals(90, ImageDecodeRules.exifRotationDegrees(6))
        assertEquals(90, ImageDecodeRules.exifRotationDegrees(5))
        assertEquals(180, ImageDecodeRules.exifRotationDegrees(3))
        assertEquals(270, ImageDecodeRules.exifRotationDegrees(8))
        assertEquals(270, ImageDecodeRules.exifRotationDegrees(7))
        assertEquals(0, ImageDecodeRules.exifRotationDegrees(1))
        assertEquals(0, ImageDecodeRules.exifRotationDegrees(2))
        assertEquals(0, ImageDecodeRules.exifRotationDegrees(0))
        assertEquals(0, ImageDecodeRules.exifRotationDegrees(-1))
        assertEquals(1, ImageDecodeRules.exifSwapsDimensions(90))
        assertEquals(1, ImageDecodeRules.exifSwapsDimensions(270))
        assertEquals(0, ImageDecodeRules.exifSwapsDimensions(180))
        assertEquals(0, ImageDecodeRules.exifSwapsDimensions(0))
    }
}
