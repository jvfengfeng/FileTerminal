
package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// 第578批：图片查看器图片本体与加载圈读屏 UI 复查纯逻辑（手工核算）。
// 1) imageContentDescription578：图片本体回「图片：<完整原名>」，空名回「图片」。
// 2) loadingContentDescription578：加载圈恒回「图片加载中」。
// 既有口径回归：536 标题/错误行读屏、263/335 标题截断保扩展、240 错误短文案、435/509 副标题页码、374 菜单序。
class BmeBatch578ImageViewerBodyUiTest {

    @Test fun imageContentDescription578() {
        assertEquals("图片：a.jpg", ImageViewerRules.imageContentDescription578("a.jpg"))
        assertEquals("图片：a.jpg", ImageViewerRules.imageContentDescription578("  a.jpg  "))
        // 长名读屏回完整原名，与 536 标题读屏同源（视觉截断不变）
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals("图片：" + longName, ImageViewerRules.imageContentDescription578(longName))
        // 空名挡位回裸「图片」，不误报为空讲解名
        assertEquals("图片", ImageViewerRules.imageContentDescription578(null))
        assertEquals("图片", ImageViewerRules.imageContentDescription578(""))
        assertEquals("图片", ImageViewerRules.imageContentDescription578("   "))
    }

    @Test fun loadingContentDescription578() {
        assertEquals("图片加载中", ImageViewerRules.loadingContentDescription578())
        // 与错误行短文案分档同前缀（加载中 vs 失败），不混报
        assertEquals("图片加载失败", ImageViewerRules.errorShortText(null))
    }

    @Test fun regression536_263_335_240_435_374() {
        // 536：标题/错误行读屏本体不变（578 只给图片本体与加载圈补讲解名）
        assertEquals("a.jpg", ImageViewerRules.titleContentDescription536("  a.jpg  "))
        assertEquals("", ImageViewerRules.titleContentDescription536(null))
        assertEquals("图片加载失败", ImageViewerRules.errorContentDescription536("图片加载失败"))
        assertEquals("", ImageViewerRules.errorContentDescription536(null))
        // 263/335：视觉标题截24字保扩展逐值不变
        val longName = "IMG_20260101_1234567890.jpg"
        assertEquals("IMG_20260101_123456….jpg", ImageViewerRules.ellipsizedTitle(longName))
        // 240：错误短文案路径只留末段逐值不变
        assertEquals("bad.jpg", ImageViewerRules.errorShortText(IOException("/sdcard/DCIM/bad.jpg")))
        // 435/509：副标题单张抑制与钳后页码不变
        assertEquals(0, ImageViewerRules.subtitlePage435(0, 1))
        assertEquals(1, ImageViewerRules.subtitlePage435(0, 5))
        assertEquals(5, ImageViewerRules.subtitlePageAfterDelete509(9, 5))
        // 374：菜单序分享在前删除殿后、危险分类不变
        assertEquals(listOf(10, 20), ImageViewerRules.overflowMenuOrder435(10, 20))
        assertTrue(ImageViewerRules.isDangerousAction374(20, 20))
        assertFalse(ImageViewerRules.isDangerousAction374(10, 20))
    }
}
