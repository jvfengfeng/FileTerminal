package me.zhanghai.android.files.viewer.image

import me.zhanghai.android.files.viewer.image.ImageViewerRules.PageState509
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第509批：图片查看器纯逻辑（手工核算）。
// 1) 初始页钳制：越界入参钳到合法范围，负数钳 0，总数非正回 0，合法原样。
// 2) 删后副标题页码：多张钳制后 1 基显示、单张不显（0）、空列表回 0。
// 3) 单页三态：错误优先于加载，就绪与加载其余分支不混淆。
// 4) 大图倍率短提示与翻页门控同 418 口径：非法或不大于 1 回空，放大显一位小数，门控同步。
// 既有口径回归：150 删后钳制、263/335 长名截断保扩展名、286 双击钳与边界提示、418 倍率与副标题、435 菜单序。
class BmeBatch509ImageViewerUiTest {

    @Test fun clampInitialIndex509() {
        assertEquals(0, ImageViewerRules.clampInitialIndex509(0, 5))
        assertEquals(2, ImageViewerRules.clampInitialIndex509(2, 5))
        assertEquals(4, ImageViewerRules.clampInitialIndex509(4, 5))
        // 越界钳到末页、负钳到首页
        assertEquals(4, ImageViewerRules.clampInitialIndex509(99, 5))
        assertEquals(0, ImageViewerRules.clampInitialIndex509(-3, 5))
        // 单张恒 0；总数非正回 0（空列表门控承接关闭）
        assertEquals(0, ImageViewerRules.clampInitialIndex509(3, 1))
        assertEquals(0, ImageViewerRules.clampInitialIndex509(2, 0))
        assertEquals(0, ImageViewerRules.clampInitialIndex509(2, -1))
    }

    @Test fun subtitlePageAfterDelete509() {
        // 多张：删后当前页钳制后 1 基页码（与 435 同源）
        assertEquals(1, ImageViewerRules.subtitlePageAfterDelete509(0, 5))
        assertEquals(3, ImageViewerRules.subtitlePageAfterDelete509(2, 5))
        assertEquals(5, ImageViewerRules.subtitlePageAfterDelete509(9, 5))
        // 删到单张不显示副标题（0），删空回 0
        assertEquals(0, ImageViewerRules.subtitlePageAfterDelete509(0, 1))
        assertEquals(0, ImageViewerRules.subtitlePageAfterDelete509(0, 0))
        assertEquals(0, ImageViewerRules.subtitlePageAfterDelete509(3, -2))
        // 与初始页钳制串联：启动越界入页钳制后再取副标题不越界
        val start509 = ImageViewerRules.clampInitialIndex509(99, 5)
        assertEquals(5, ImageViewerRules.subtitlePageAfterDelete509(start509, 5))
    }

    @Test fun pageState509() {
        assertEquals(PageState509.LOADING, ImageViewerRules.pageState509(loading = true, hasError = false))
        assertEquals(PageState509.ERROR, ImageViewerRules.pageState509(loading = false, hasError = true))
        // 迟到错误回调：加载未关但错误已置位，错误优先不被进度覆盖
        assertEquals(PageState509.ERROR, ImageViewerRules.pageState509(loading = true, hasError = true))
        assertEquals(PageState509.READY, ImageViewerRules.pageState509(loading = false, hasError = false))
    }

    @Test fun largeImageScale509Matches418() {
        // 大图短提示与 418 同字面口径（手工复算 1.05f 得 1.0 倍为 418 既定二进制口径）
        assertEquals("", ImageViewerRules.largeImageScaleHint509(1f))
        assertEquals("", ImageViewerRules.largeImageScaleHint509(0.5f))
        assertEquals("", ImageViewerRules.largeImageScaleHint509(Float.NaN))
        assertEquals("", ImageViewerRules.largeImageScaleHint509(Float.POSITIVE_INFINITY))
        assertEquals("1.5 倍", ImageViewerRules.largeImageScaleHint509(1.5f))
        assertEquals("2.0 倍", ImageViewerRules.largeImageScaleHint509(2f))
        assertEquals("1.0 倍", ImageViewerRules.largeImageScaleHint509(1.01f))
        // 翻页门控同 418：回正（含 epsilon 内）恢复，放大禁翻
        assertTrue(ImageViewerRules.largeImageShouldAllowPagerSwipe509(1f))
        assertTrue(ImageViewerRules.largeImageShouldAllowPagerSwipe509(1.001f))
        assertTrue(ImageViewerRules.largeImageShouldAllowPagerSwipe509(Float.NaN))
        assertFalse(ImageViewerRules.largeImageShouldAllowPagerSwipe509(1.5f))
        assertFalse(ImageViewerRules.largeImageShouldAllowPagerSwipe509(4f))
        // 与 418 原函数字面一致（单源复用防漂移双锁）
        assertEquals(ImageViewerRules.scaleHintText418(2.96f), ImageViewerRules.largeImageScaleHint509(2.96f))
        assertEquals(ImageViewerRules.shouldAllowPagerSwipe418(2f), ImageViewerRules.largeImageShouldAllowPagerSwipe509(2f))
    }

    @Test fun regression150And263And286And435() {
        // 150：删后索引钳制（空回 -1）
        assertEquals(-1, ImageViewerRules.clampIndexAfterDelete(2, 0))
        assertEquals(1, ImageViewerRules.clampIndexAfterDelete(4, 2))
        assertEquals(2, ImageViewerRules.clampIndexAfterDelete(2, 5))
        // 263/335：长文件名保留扩展名截断共 24 字
        assertEquals("photo.jpg", ImageViewerRules.ellipsizedTitle("photo.jpg"))
        assertEquals(24, ImageViewerRules.ellipsizedTitle("abcdefghijklmnopqrstuv.jpg").length)
        assertEquals("abcdefghijklmnopqrs….jpg", ImageViewerRules.ellipsizedTitle("abcdefghijklmnopqrstuv.jpg"))
        // 286：双击倍率钳制与首尾边界提示
        assertEquals(3f, ImageViewerRules.clampDoubleTapZoomScale(9f), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(0.25f), 0f)
        assertEquals("已经是最后一张", ImageViewerRules.boundaryPagerHint(4, 5, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(2, 5, true))
        // 435：溢出菜单序分享在前删除殿后（374 危险后置）
        assertEquals(listOf(100, 200), ImageViewerRules.overflowMenuOrder435(100, 200))
        assertTrue(ImageViewerRules.isDangerousAction374(200, 200))
        assertFalse(ImageViewerRules.isDangerousAction374(100, 200))
        // 240：错误短文案未知异常回通用句、长串截 80
        assertEquals("图片加载失败", ImageViewerRules.errorShortText(null))
        assertEquals(80, ImageViewerRules.errorShortText(RuntimeException("x".repeat(100))).length)
    }
}