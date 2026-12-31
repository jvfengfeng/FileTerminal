package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

// 第355批：系统栏与挖孔安全区纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch355SafeAreaTest {

    @Test fun landscapeSideInsetOnlyInLandscape() {
        // 横屏横向挖孔取较大侧：左88右0 -> 88；左40右64 -> 64；左0右0 -> 0
        assertEquals(88, ResponsiveLayout.landscapeSafeInsetDp(true, 88, 0))
        assertEquals(64, ResponsiveLayout.landscapeSafeInsetDp(true, 40, 64))
        assertEquals(0, ResponsiveLayout.landscapeSafeInsetDp(true, 0, 0))
        // 竖屏恒 0（挖孔在顶部短边由状态栏区处理，横向不留白避免重复留白）
        assertEquals(0, ResponsiveLayout.landscapeSafeInsetDp(false, 88, 64))
        assertEquals(0, ResponsiveLayout.landscapeSafeInsetDp(false, 0, 0))
    }

    @Test fun landscapeSideInsetClampsNegatives() {
        // 负数按 0 钳制：左 -20 右 30 横屏 -> 30；双负横屏 -> 0；单负与零横屏 -> 0
        assertEquals(30, ResponsiveLayout.landscapeSafeInsetDp(true, -20, 30))
        assertEquals(0, ResponsiveLayout.landscapeSafeInsetDp(true, -20, -5))
        assertEquals(0, ResponsiveLayout.landscapeSafeInsetDp(true, -1, 0))
    }

    @Test fun bottomInsetTakesLargerAndClamps() {
        // 底部取较大者：手势条16挖孔底0 -> 16；三键48挖孔底12 -> 48；挖孔底28系统条8 -> 28
        assertEquals(16, ResponsiveLayout.bottomSafeInsetDp(16, 0))
        assertEquals(48, ResponsiveLayout.bottomSafeInsetDp(48, 12))
        assertEquals(28, ResponsiveLayout.bottomSafeInsetDp(8, 28))
        // 双零回 0；负数钳 0：-10 与 4 -> 4；双负 -> 0
        assertEquals(0, ResponsiveLayout.bottomSafeInsetDp(0, 0))
        assertEquals(4, ResponsiveLayout.bottomSafeInsetDp(-10, 4))
        assertEquals(0, ResponsiveLayout.bottomSafeInsetDp(-3, -9))
    }
}
