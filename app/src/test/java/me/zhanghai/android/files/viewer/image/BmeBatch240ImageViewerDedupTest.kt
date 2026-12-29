package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BmeBatch240ImageViewerDedupTest {

    @Test fun errorShortTextTruncatesAndShortens() {
        // 空异常回通用失败文案
        assertEquals("图片加载失败", ImageViewerRules.errorShortText(null))
        // 无消息异常只留简单类名
        assertEquals("IOException", ImageViewerRules.errorShortText(IOException()))
        assertEquals("IllegalStateException", ImageViewerRules.errorShortText(IllegalStateException()))
        // 短消息原样（无斜杠不截段）
        assertEquals("解码失败", ImageViewerRules.errorShortText(IOException("解码失败")))
        // 含长路径时只留末段文件名，与顶栏文件名信息不再整串重复
        assertEquals("photo_final_v2.jpg 打开失败", ImageViewerRules.errorShortText(IOException("/storage/emulated/0/DCIM/photo_final_v2.jpg 打开失败")))
        assertEquals("打开失败 photo.jpg", ImageViewerRules.errorShortText(IOException("打开失败 photo.jpg")))
        // 多行消息只取首行
        assertEquals("第一行错误", ImageViewerRules.errorShortText(IOException("第一行错误\n第二行堆栈")))
        // 超 80 字截断到 80
        val longMessage = "错".repeat(100)
        val truncated = ImageViewerRules.errorShortText(IOException(longMessage))
        assertEquals(80, truncated.length)
        assertEquals(longMessage.substring(0, 80), truncated)
        // 含反斜杠路径末段截取（Windows 风格路径，双写兼容）
        val winPath = "C:\\\\Users\\\\test\\\\img.png 加载失败"
        val winResult = ImageViewerRules.errorShortText(IOException(winPath))
        assertEquals("img.png 加载失败", winResult)
    }

    @Test fun titleEllipsizeGate() {
        // 空与短名不处理（长度不超 4）
        assertFalse(ImageViewerRules.titleNeedsEllipsize(null))
        assertFalse(ImageViewerRules.titleNeedsEllipsize(""))
        assertTrue(ImageViewerRules.titleNeedsEllipsize("a.jpg"))
        assertFalse(ImageViewerRules.titleNeedsEllipsize("ab"))
        assertFalse(ImageViewerRules.titleNeedsEllipsize("abcd"))
        // 超过 4 字需省略处理（a.jpg 为 5 字同属此类）
        assertTrue(ImageViewerRules.titleNeedsEllipsize("abcde"))
        assertTrue(ImageViewerRules.titleNeedsEllipsize("IMG_20260101_123456.jpg"))
        // 首尾空白先 trim 再量长
        assertFalse(ImageViewerRules.titleNeedsEllipsize("  ab  "))
        assertTrue(ImageViewerRules.titleNeedsEllipsize("  abcde  "))
    }
}
