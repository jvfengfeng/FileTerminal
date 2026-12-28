package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第176批之后第177批：画中画进入退出边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch177PipBoundaryTest {

    @Test fun centerHintHiddenInPip() {
        // 画中画内三类提示全隐：错误、预览、操作提示任一存在均不显示
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(true, false, false, true))
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(false, true, false, true))
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, true, true))
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(true, true, true, true))
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, false, true))
        // 普通态：任一存在即显示提示区，与既有中央 when 同口径
        assertTrue(PictureInPictureSupport.shouldShowCenterHintInPip(true, false, false, false))
        assertTrue(PictureInPictureSupport.shouldShowCenterHintInPip(false, true, false, false))
        assertTrue(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, true, false))
        assertTrue(PictureInPictureSupport.shouldShowCenterHintInPip(true, true, true, false))
        // 普通态且三者皆无：不显示
        assertFalse(PictureInPictureSupport.shouldShowCenterHintInPip(false, false, false, false))
    }

    @Test fun clampRatioExtremeValues() {
        // 与 BmeBatch50Test 既有断言对账：恰界比值原样返回、进入钳制由高度或宽度加一抬过界
        assertEquals(Pair(1920, 1080), PictureInPictureSupport.clampRatio(1920, 1080))
        assertEquals(Pair(16, 9), PictureInPictureSupport.clampRatio(0, 0))
        assertEquals(Pair(454, 1080), PictureInPictureSupport.clampRatio(0, 1080))
        assertEquals(Pair(1080, 452), PictureInPictureSupport.clampRatio(1080, 0))
        assertEquals(Pair(3840, 1607), PictureInPictureSupport.clampRatio(3840, 1080))
        assertEquals(Pair(1080, 1920), PictureInPictureSupport.clampRatio(1080, 1920))
        assertEquals(Pair(1613, 3840), PictureInPictureSupport.clampRatio(1080, 3840))
        assertEquals(Pair(100, 100), PictureInPictureSupport.clampRatio(100, 100))
        // 负尺寸同零尺寸回退默认边：-5 视为无效取默认宽 16，高 1080 下界钳制新宽 (1080*0.42).toInt()+1=454
        assertEquals(Pair(454, 1080), PictureInPictureSupport.clampRatio(-5, 1080))
        assertEquals(Pair(16, 9), PictureInPictureSupport.clampRatio(-1, -1))
    }
}
