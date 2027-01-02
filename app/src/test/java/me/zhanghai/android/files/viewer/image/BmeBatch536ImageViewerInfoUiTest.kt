package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// 第536批：图片查看器信息面（顶栏标题/副标题与加载错误行）UI 复查纯逻辑（手工核算）。
// 注：本应用无独立信息面板，图片信息走顶栏标题/页码副标题与属性弹窗（535），本批不虚构新面板。
// 1) titleContentDescription536：长标题读屏回完整文件名，视觉263/335截断不变。
// 2) errorContentDescription536：错误行读屏回短文案全文，视觉两行省略不变。
// 既有口径回归：263/335标题截断保扩展、240错误短文案、435/509副标题页码、374危险菜单序。
class BmeBatch536ImageViewerInfoUiTest {

    @Test fun titleContentDescription() {
        // 短名：与视觉标题逐字同；长名：视觉截24字，读屏回完整原名
        assertEquals("a.jpg", ImageViewerRules.titleContentDescription536("a.jpg"))
        assertEquals("a.jpg", ImageViewerRules.titleContentDescription536("  a.jpg  "))
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals(27, longName.length)
        assertEquals(24, ImageViewerRules.ellipsizedTitle(longName).length)
        assertEquals(longName, ImageViewerRules.titleContentDescription536(longName))
        // 空回空串（调用方接空转 null）
        assertEquals("", ImageViewerRules.titleContentDescription536(null))
        assertEquals("", ImageViewerRules.titleContentDescription536(""))
        assertEquals("", ImageViewerRules.titleContentDescription536("   "))
    }

    @Test fun errorContentDescription() {
        assertEquals("图片加载失败", ImageViewerRules.errorContentDescription536("图片加载失败"))
        assertEquals("图片加载失败", ImageViewerRules.errorContentDescription536("  图片加载失败  "))
        assertEquals("", ImageViewerRules.errorContentDescription536(null))
        assertEquals("", ImageViewerRules.errorContentDescription536("   "))
        // 240短文案整值回读屏（不经截断再切）
        val short536 = ImageViewerRules.errorShortText(IOException("/sdcard/DCIM/bad.jpg"))
        assertEquals(short536, ImageViewerRules.errorContentDescription536(short536))
    }

    @Test fun regression263_335_240_435_509() {
        // 263/335：长名截24字保扩展名逐值不变
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals("IMG_20260101_123456\u2026.jpg", ImageViewerRules.ellipsizedTitle(longName))
        assertEquals("a".repeat(24), ImageViewerRules.ellipsizedTitle("a".repeat(24)))
        // 240：错误短文案空消息走类名、路径只留末段逐值不变
        assertEquals("IOException", ImageViewerRules.errorShortText(IOException()))
        assertEquals("bad.jpg", ImageViewerRules.errorShortText(IOException("/sdcard/DCIM/bad.jpg")))
        // 435/509：副标题单张抑制与01基页码逐值不变
        assertEquals(0, ImageViewerRules.subtitlePage435(0, 1))
        assertEquals(1, ImageViewerRules.subtitlePage435(0, 5))
        assertEquals(5, ImageViewerRules.subtitlePageAfterDelete509(9, 5))
        // 374：溢出菜单分享在前删除殿后逐值不变
        assertEquals(listOf(10, 20), ImageViewerRules.overflowMenuOrder435(10, 20))
        assertTrue(ImageViewerRules.isDangerousAction374(20, 20))
        assertFalse(ImageViewerRules.isDangerousAction374(10, 20))
    }
}
