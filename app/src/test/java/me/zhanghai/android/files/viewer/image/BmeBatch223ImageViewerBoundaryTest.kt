package me.zhanghai.android.files.viewer.image

import me.zhanghai.android.files.reader.ImageDecodeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch223ImageViewerBoundaryTest {

    @Test fun exifMirrorPlan() {
        assertEquals(Triple(0, false, false), ImageDecodeRules.exifTransformPlan(1))
        assertEquals(Triple(0, true, false), ImageDecodeRules.exifTransformPlan(2))
        assertEquals(Triple(180, false, false), ImageDecodeRules.exifTransformPlan(3))
        assertEquals(Triple(0, false, true), ImageDecodeRules.exifTransformPlan(4))
        assertEquals(Triple(90, true, false), ImageDecodeRules.exifTransformPlan(5))
        assertEquals(Triple(90, false, false), ImageDecodeRules.exifTransformPlan(6))
        assertEquals(Triple(270, true, false), ImageDecodeRules.exifTransformPlan(7))
        assertEquals(Triple(270, false, false), ImageDecodeRules.exifTransformPlan(8))
        assertEquals(Triple(0, false, false), ImageDecodeRules.exifTransformPlan(0))
        assertEquals(Triple(0, false, false), ImageDecodeRules.exifTransformPlan(-1))
        assertTrue(ImageDecodeRules.exifNeedsHorizontalFlip(2))
        assertTrue(ImageDecodeRules.exifNeedsHorizontalFlip(5))
        assertTrue(ImageDecodeRules.exifNeedsHorizontalFlip(7))
        assertFalse(ImageDecodeRules.exifNeedsHorizontalFlip(4))
        assertFalse(ImageDecodeRules.exifNeedsHorizontalFlip(6))
        assertTrue(ImageDecodeRules.exifNeedsVerticalFlip(4))
        assertFalse(ImageDecodeRules.exifNeedsVerticalFlip(7))
        assertFalse(ImageDecodeRules.exifNeedsVerticalFlip(2))
    }

    @Test fun gifFrameLimit() {
        assertEquals(104857600L, ImageViewerRules.MAX_GIF_FRAME_BYTES)
        assertEquals(2048, ImageViewerRules.GIF_REQUEST_MAX_EDGE_PX)
        assertFalse(ImageViewerRules.gifFrameExceedsLimit(5120, 5120))
        assertTrue(ImageViewerRules.gifFrameExceedsLimit(5121, 5120))
        assertTrue(ImageViewerRules.gifFrameExceedsLimit(23170, 23170))
        assertFalse(ImageViewerRules.gifFrameExceedsLimit(1000, 1000))
        assertFalse(ImageViewerRules.gifFrameExceedsLimit(0, 1000))
        assertFalse(ImageViewerRules.gifFrameExceedsLimit(1000, -1))
        assertFalse(ImageViewerRules.shouldUseLargeImageView(30000, 30000, true))
        assertTrue(ImageViewerRules.shouldUseLargeImageView(30000, 30000, false))
    }
}
