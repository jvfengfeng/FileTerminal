package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第358批：进度气泡内缩与拖动让位纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch358SeekBubbleTest {

    @Test fun bubbleInsetEndsAndMiddle() {
        // 宽度 72：左端 fraction 0 -> 半宽内缩 36（气泡中心贴左端防溢出）；右端 1 -> 36；中点 0.5 -> 36
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(0f, 72))
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(1f, 72))
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(0.5f, 72))
        // 四分之一：72*0.25=18 内缩 18（未超半宽取跟随值）
        assertEquals(18, ResponsiveLayout.bubbleInsetDp(0.25f, 72))
        // 三分之二：72*0.666 约 47 超半宽 36 钳到 36
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(0.666f, 72))
    }

    @Test fun bubbleInsetFallbackAndClamp() {
        // 气泡宽非正回退默认 72：0 -> 36；负数 -> 36
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(0f, 0))
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(0.5f, -10))
        // fraction 越界钳到端：-0.2 按 0 -> 36? 左端内缩为半宽 36；1.5 按 1 -> 36
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(-0.2f, 72))
        assertEquals(36, ResponsiveLayout.bubbleInsetDp(1.5f, 72))
        // 小气泡宽 40 左端：半宽 20
        assertEquals(20, ResponsiveLayout.bubbleInsetDp(0f, 40))
        assertEquals(10, ResponsiveLayout.bubbleInsetDp(0.25f, 40))
    }

    @Test fun mainProgressYieldWhileDragging() {
        // 非拖动恒显主行（气泡不接管）；拖动且气泡非空让位；拖动气泡为空主行回显防无读数
        assertTrue(ResponsiveLayout.showMainProgressWhileDragging(false, ""))
        assertTrue(ResponsiveLayout.showMainProgressWhileDragging(false, "12 / 100"))
        assertFalse(ResponsiveLayout.showMainProgressWhileDragging(true, "12 / 100"))
        assertTrue(ResponsiveLayout.showMainProgressWhileDragging(true, ""))
        assertTrue(ResponsiveLayout.showMainProgressWhileDragging(true, "  "))
    }

    @Test fun minTimeTextWidthFallback() {
        // 传入原样（达下限）：120 -> 120；60 -> 60
        assertEquals(120, ResponsiveLayout.minTimeTextWidthDp(120))
        assertEquals(60, ResponsiveLayout.minTimeTextWidthDp(60))
        // 非正回退默认 120：0 -> 120；-5 -> 120
        assertEquals(120, ResponsiveLayout.minTimeTextWidthDp(0))
        assertEquals(120, ResponsiveLayout.minTimeTextWidthDp(-5))
        // 过小钳到下限 40：30 -> 40；39 -> 40；40 -> 40
        assertEquals(40, ResponsiveLayout.minTimeTextWidthDp(30))
        assertEquals(40, ResponsiveLayout.minTimeTextWidthDp(39))
        assertEquals(40, ResponsiveLayout.minTimeTextWidthDp(40))
    }
}
