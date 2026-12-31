package me.zhanghai.android.files.viewer.image

import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.viewer.text.TextEncodingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 第335批 图片查看器与文本编辑器 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch335ViewerUiTest {

    @Test fun ellipsizedTitlePreservesExtension() {
        // 第335批：长名保留扩展名（上限 24；扩展名 .jpg 4 字，保前 19 字加省略号加扩展名）
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals(27, longName.length)
        val cut = ImageViewerRules.ellipsizedTitle(longName)
        assertEquals("IMG_20260101_1234567\u2026.jpg", cut)
        assertEquals(24, cut.length)
        assertTrue(cut.endsWith(".jpg"))
        // 无扩展名长名仍按第263批尾截（前 23 字加省略号共 24）
        val noExt = ImageViewerRules.ellipsizedTitle("a".repeat(25))
        assertEquals("a".repeat(23) + "\u2026", noExt)
        assertEquals(24, noExt.length)
        // 恰 24 字原样；短名与空白首尾修剪口径不变
        assertEquals("a".repeat(24), ImageViewerRules.ellipsizedTitle("a".repeat(24)))
        assertEquals("abcde", ImageViewerRules.ellipsizedTitle("  abcde  "))
        assertEquals("", ImageViewerRules.ellipsizedTitle(null))
    }

    @Test fun failureToastUsesCappedFileName() {
        // 第335批：失败提示内文件名经截断口径，超长名不再原样撑长 Toast
        val longName = "b".repeat(40) + ".txt"
        val imageName = ImageViewerRules.ellipsizedTitle(longName)
        assertEquals(24, imageName.length)
        assertTrue(imageName.endsWith(".txt"))
        val describedImage = ErrorMessageRules.describeFailure("\u5220\u9664", imageName, IOException("No space left on device"))
        assertTrue(describedImage.contains(imageName))
        assertTrue(describedImage.length < describedImageLiteralLength175())
        // 文本编辑器侧走既有 displayTitle（28 字保留扩展名）
        val textName = TextEncodingRules.displayTitle(longName, false)
        assertEquals(28, textName.length)
        assertTrue(textName.endsWith(".txt"))
        val describedText = ErrorMessageRules.describeFailure("\u4fdd\u5b58", textName, IOException("No space left on device"))
        assertTrue(describedText.contains(textName))
    }

    private fun describedImageLiteralLength175(): Int {
        // 手工核算：全名 44 字直接拼入时文案总长至少大于截断拼入文案（截断版见上）
        val full = ErrorMessageRules.describeFailure("\u5220\u9664", "b".repeat(40) + ".txt", IOException("No space left on device"))
        return full.length + 1
    }

    @Test fun baseLineRegression() {
        // 回归：第263批副标题显隐与第241批已改标记口径不变
        assertEquals(false, ImageViewerRules.shouldShowSubtitle(1))
        assertEquals(true, ImageViewerRules.shouldShowSubtitle(2))
        assertEquals("*notes.txt", TextEncodingRules.displayTitle("notes.txt", true))
        assertEquals("notes.txt", TextEncodingRules.displayTitle("notes.txt", false))
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("UTF-8"))
    }
}
