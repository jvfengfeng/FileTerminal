package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch374ImageViewerBarUiTest {

    @Test fun dangerousClassification() {
        assertTrue(ImageViewerRules.isDangerousAction374(100, 100))
        assertFalse(ImageViewerRules.isDangerousAction374(200, 100))
        assertFalse(ImageViewerRules.isDangerousAction374(0, 100))
    }

    @Test fun actionSortDangerLast() {
        assertEquals(listOf(200, 100), ImageViewerRules.sortActions374(listOf(100, 200), 100))
        assertEquals(listOf(200, 100), ImageViewerRules.sortActions374(listOf(200, 100), 100))
        assertEquals(listOf(1, 2, 3), ImageViewerRules.sortActions374(listOf(1, 2, 3), 99))
        assertEquals(emptyList<Int>(), ImageViewerRules.sortActions374(emptyList(), 100))
    }

    @Test fun titleEllipsizeRegression() {
        assertEquals("photo.jpg", ImageViewerRules.ellipsizedTitle("photo.jpg"))
        assertEquals("a.jpg", ImageViewerRules.ellipsizedTitle("a.jpg"))
        assertEquals("", ImageViewerRules.ellipsizedTitle(null))
        // CI #566 手工复算：输入 26 字，扩展名 .jpg 长 4，保留前 24-1-4=19 字加省略号加扩展名共 24 字
        assertEquals("abcdefghijklmnopqrs….jpg", ImageViewerRules.ellipsizedTitle("abcdefghijklmnopqrstuv.jpg"))
    }

    @Test fun subtitleAndBoundaryRegression() {
        assertFalse(ImageViewerRules.shouldShowSubtitle(1))
        assertFalse(ImageViewerRules.shouldShowSubtitle(0))
        assertTrue(ImageViewerRules.shouldShowSubtitle(2))
        assertEquals("已经是第一张", ImageViewerRules.boundaryPagerHint(0, 5, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(0, 5, false))
    }
}
