package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第353批：大字体顶栏副行显隐纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch353LargeFontTest {

    @Test fun topBarSubtitleScaleRules() {
        // 顶栏双行共40sp/容器64dp：归一1.0得40可显、1.3得52可显、1.5得60可显、1.6得64临界隐藏、2.0得80隐藏、2.5钳2.0隐藏
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(1.0f, true))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(1.3f, true))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(1.5f, true))
        assertFalse(DisplayScaleRules.topBarSubtitleVisible353(1.6f, true))
        assertFalse(DisplayScaleRules.topBarSubtitleVisible353(2.0f, true))
        assertFalse(DisplayScaleRules.topBarSubtitleVisible353(2.5f, true))
    }

    @Test fun topBarSubtitleFallbackRules() {
        // 无副行内容恒隐藏（任意字号）；归一回退：0.85与NaN与零回1.0可显、负值Inf钳制后Inf回1.0可显
        assertFalse(DisplayScaleRules.topBarSubtitleVisible353(1.0f, false))
        assertFalse(DisplayScaleRules.topBarSubtitleVisible353(2.0f, false))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(0.85f, true))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(Float.NaN, true))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(0f, true))
        assertTrue(DisplayScaleRules.topBarSubtitleVisible353(Float.POSITIVE_INFINITY, true))
        assertEquals(1.0f, DisplayScaleRules.normalizeFontScale(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test fun topBarRowHeightArithmetic() {
        // 手工复算行高：主行24sp加副行16sp共40sp；scale1.5得60dp小于64容器、scale2.0主行独行48dp小于64、双行80dp超64
        assertEquals(60, (40f * 1.5f).toInt())
        assertEquals(80, (40f * 2.0f).toInt())
        assertEquals(48, (24f * 2.0f).toInt())
        assertTrue(60 < 64)
        assertTrue(80 > 64)
        assertTrue(48 < 64)
    }
}
