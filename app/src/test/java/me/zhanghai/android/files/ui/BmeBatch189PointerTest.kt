package me.zhanghai.android.files.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch189PointerTest {

    @Test fun secondaryButtonActsAsLongPress() {
        assertTrue(PointerInputPolicy.secondaryActsAsLongPress(true, true))
        assertFalse(PointerInputPolicy.secondaryActsAsLongPress(true, false))
        assertFalse(PointerInputPolicy.secondaryActsAsLongPress(false, true))
        assertFalse(PointerInputPolicy.secondaryActsAsLongPress(false, false))
    }

    @Test fun pinchScaleClamps() {
        // 起始 1.0 乘 2.0 得 2.0；起始 2.0 再乘 3.0 为 6.0 钳到上限 4.0；缩小到 0.5 钳到下限 1.0
        assertEquals(2.0f, PointerInputPolicy.pinchScale(1.0f, 2.0f), 0.001f)
        assertEquals(4.0f, PointerInputPolicy.pinchScale(2.0f, 3.0f), 0.001f)
        assertEquals(1.0f, PointerInputPolicy.pinchScale(1.0f, 0.5f), 0.001f)
        assertEquals(2.0f, PointerInputPolicy.pinchScale(Float.NaN, 2.0f), 0.001f)
        assertEquals(1.0f, PointerInputPolicy.pinchScale(Float.POSITIVE_INFINITY, 0.5f), 0.001f)
    }

    @Test fun hoverAlphaThreeStates() {
        assertEquals(1.0f, PointerInputPolicy.hoverBackgroundAlpha(true, true), 0.001f)
        assertEquals(1.0f, PointerInputPolicy.hoverBackgroundAlpha(true, false), 0.001f)
        assertEquals(0.08f, PointerInputPolicy.hoverBackgroundAlpha(false, true), 0.001f)
        assertEquals(0.0f, PointerInputPolicy.hoverBackgroundAlpha(false, false), 0.001f)
    }
}
