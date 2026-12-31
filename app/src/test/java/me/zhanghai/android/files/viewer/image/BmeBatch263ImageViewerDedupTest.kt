package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch263ImageViewerDedupTest {

    @Test fun ellipsizedTitleTruncatesLongNameTo24() {
        // 手工核算：24 字上限；第335批起长名保留扩展名，前19字加省略号加.jpg共24字
        assertEquals(24, ImageViewerRules.TITLE_MAX_LENGTH)
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals(27, longName.length)
        val truncated = ImageViewerRules.ellipsizedTitle(longName)
        assertEquals(24, truncated.length)
        assertEquals(longName.take(19) + "….jpg", truncated)
        assertTrue(truncated.endsWith(".jpg"))
        // 恰 24 字原样不截断
        val exact24 = "a".repeat(24)
        assertEquals(exact24, ImageViewerRules.ellipsizedTitle(exact24))
        // 25 字截断为 24 字
        assertEquals("a".repeat(23) + "…", ImageViewerRules.ellipsizedTitle("a".repeat(25)))
    }

    @Test fun ellipsizedTitleKeepsShortNameUntouched() {
        // 门控未过（trim 后不超 4 字）原样返回，含空与纯空白
        assertEquals("", ImageViewerRules.ellipsizedTitle(null))
        assertEquals("", ImageViewerRules.ellipsizedTitle(""))
        assertEquals("ab", ImageViewerRules.ellipsizedTitle("ab"))
        assertEquals("abcd", ImageViewerRules.ellipsizedTitle("abcd"))
        // 5 字过门控但未超 24 字上限，原样返回
        assertEquals("a.jpg", ImageViewerRules.ellipsizedTitle("a.jpg"))
        assertEquals("abcde", ImageViewerRules.ellipsizedTitle("abcde"))
    }

    @Test fun subtitleOnlyWhenMoreThanOneImage() {
        // 手工核算：总数大于 1 才显示页码副标题，单张与空列表不显示
        assertFalse(ImageViewerRules.shouldShowSubtitle(0))
        assertFalse(ImageViewerRules.shouldShowSubtitle(1))
        assertFalse(ImageViewerRules.shouldShowSubtitle(-3))
        assertTrue(ImageViewerRules.shouldShowSubtitle(2))
        assertTrue(ImageViewerRules.shouldShowSubtitle(100))
    }
}
