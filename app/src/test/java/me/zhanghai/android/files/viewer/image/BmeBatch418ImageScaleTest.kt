package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第418批：图片查看器缩放手势与页码指示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch418ImageScaleTest {

    @Test fun zoomedAndSwipeGate418() {
        assertFalse(ImageViewerRules.isZoomed418(1f))
        assertFalse(ImageViewerRules.isZoomed418(0.5f))
        assertFalse(ImageViewerRules.isZoomed418(1.001f))
        assertTrue(ImageViewerRules.isZoomed418(1.002f))
        assertTrue(ImageViewerRules.isZoomed418(2f))
        assertFalse(ImageViewerRules.isZoomed418(Float.NaN))
        assertFalse(ImageViewerRules.isZoomed418(Float.POSITIVE_INFINITY))
        assertFalse(ImageViewerRules.isZoomed418(Float.NEGATIVE_INFINITY))
        assertTrue(ImageViewerRules.shouldAllowPagerSwipe418(1f))
        assertTrue(ImageViewerRules.shouldAllowPagerSwipe418(1.001f))
        assertFalse(ImageViewerRules.shouldAllowPagerSwipe418(1.5f))
        assertFalse(ImageViewerRules.shouldAllowPagerSwipe418(4f))
        assertTrue(ImageViewerRules.shouldAllowPagerSwipe418(Float.NaN))
    }

    @Test fun scaleHintText418() {
        assertEquals("", ImageViewerRules.scaleHintText418(1f))
        assertEquals("", ImageViewerRules.scaleHintText418(0.5f))
        assertEquals("", ImageViewerRules.scaleHintText418(Float.NaN))
        assertEquals("", ImageViewerRules.scaleHintText418(Float.POSITIVE_INFINITY))
        assertEquals("1.5 倍", ImageViewerRules.scaleHintText418(1.5f))
        assertEquals("2.0 倍", ImageViewerRules.scaleHintText418(2f))
        // 1.05f 二进制值略小于 1.05，乘 10 不足 10.5 经 roundToInt 得 10，文案口径为 1.0 倍（实现为准）
        assertEquals("1.0 倍", ImageViewerRules.scaleHintText418(1.05f))
        assertEquals("1.0 倍", ImageViewerRules.scaleHintText418(1.01f))
        assertEquals("3.0 倍", ImageViewerRules.scaleHintText418(2.96f))
        assertEquals("4.0 倍", ImageViewerRules.scaleHintText418(4f))
    }

    @Test fun subtitlePage418Clamp() {
        assertEquals(1, ImageViewerRules.subtitlePage418(0, 5))
        assertEquals(3, ImageViewerRules.subtitlePage418(2, 5))
        assertEquals(5, ImageViewerRules.subtitlePage418(4, 5))
        assertEquals(5, ImageViewerRules.subtitlePage418(99, 5))
        assertEquals(1, ImageViewerRules.subtitlePage418(-3, 5))
        assertEquals(0, ImageViewerRules.subtitlePage418(0, 0))
        assertEquals(0, ImageViewerRules.subtitlePage418(2, -1))
        // 单张仍走 shouldShowSubtitle 不显口径
        assertFalse(ImageViewerRules.shouldShowSubtitle(1))
        assertTrue(ImageViewerRules.shouldShowSubtitle(2))
    }

    @Test fun regression286And263() {
        // 双击倍率钳制第286批回归
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(0.25f), 0f)
        assertEquals(2f, ImageViewerRules.clampDoubleTapZoomScale(2f), 0f)
        assertEquals(3f, ImageViewerRules.clampDoubleTapZoomScale(9f), 0f)
        // 边界翻页提示第286批回归
        assertEquals("已经是第一张", ImageViewerRules.boundaryPagerHint(0, 5, true))
        assertEquals("已经是最后一张", ImageViewerRules.boundaryPagerHint(4, 5, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(2, 5, true))
        // 长文件名保留扩展名截断第335批口径回归（24 字含省略号与扩展名）
        assertEquals("abcdefghijklmnopqrs….jpg", ImageViewerRules.ellipsizedTitle("abcdefghijklmnopqrstuv.jpg"))
        assertEquals("photo.jpg", ImageViewerRules.ellipsizedTitle("photo.jpg"))
    }
}
