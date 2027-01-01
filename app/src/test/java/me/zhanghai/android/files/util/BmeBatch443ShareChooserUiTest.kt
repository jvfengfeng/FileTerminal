package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第443批 分享与打开方式选择界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch443ShareChooserUiTest {

    @Test fun multiShareTitleKeepsExtensionWithinBudget() {
        // 多文件长首名：后缀「 等N 个文件」占预算，首名截尾保短扩展名，整标题共 24 字
        assertEquals("abcdabcdabcd….jpg 等3 个文件", ShareAccessRules.shareTitle("abcd".repeat(8) + ".jpg", 3))
        assertEquals(24, ShareAccessRules.shareTitle("abcd".repeat(8) + ".jpg", 3).length)
        // 双位计数后缀更长（等12占8字），预算收窄后仍保扩展名共 24 字
        assertEquals("abcdabcdabc….jpg 等12 个文件", ShareAccessRules.shareTitle("abcd".repeat(8) + ".jpg", 12))
        assertEquals(24, ShareAccessRules.shareTitle("abcd".repeat(8) + ".jpg", 12).length)
        // 第344批既有断言变更面：多文件长名由整串尾截改保扩展（单文件断言不变见回归）
        assertEquals("x".repeat(12) + "….jpg 等3 个文件", ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 3))
    }

    @Test fun multiShareTitleFallbacksUnchanged() {
        // 无扩展名多文件回退整串尾截（第344批回退口径不变）
        assertEquals("a".repeat(23) + "…", ShareAccessRules.shareTitle("a".repeat(40), 3))
        // 过长扩展名回退整串尾截
        assertEquals("a".repeat(23) + "…", ShareAccessRules.shareTitle("a".repeat(40) + ".longextension", 3))
        // 短首名多文件逐值不变（名加计数后缀不超上限原样）
        assertEquals("photo.jpg 等3 个文件", ShareAccessRules.shareTitle("photo.jpg", 3))
        assertEquals("照片.jpg 等3 个文件", ShareAccessRules.chooserTitle404("照片.jpg", 3))
    }

    @Test fun singleAndChooserRegressions292344404() {
        // 第292/404批回归：单文件与无名回退不变
        assertEquals("photo.jpg", ShareAccessRules.shareTitle("photo.jpg", 1))
        assertEquals("打开方式", ShareAccessRules.chooserTitle404(null, 1))
        assertEquals("打开方式", ShareAccessRules.chooserTitle404("", 1))
        assertTrue(ShareAccessRules.shareTitle("photo.jpg", 1).length <= 24)
        // 第344批单文件回归：长名单文件保扩展共 24 字
        assertEquals("x".repeat(19) + "….jpg", ShareAccessRules.shareTitle("x".repeat(40) + ".jpg", 1))
        assertEquals("a".repeat(23) + "…", ShareAccessRules.shareTitle("a".repeat(40), 1))
        // 第148/219批回归：授权与结果口径未触
        assertEquals(false, ShareAccessRules.shouldGrantWrite(false))
        assertEquals(true, ShareAccessRules.shouldGrantWrite(true))
        assertEquals(ShareAccessRules.ShareOutcome.WILDCARD_SUCCESS, ShareAccessRules.outcomeOf(true, "*/*"))
        assertEquals(ShareAccessRules.ShareOutcome.SUCCESS, ShareAccessRules.outcomeOf(true, "image/*"))
    }
}
