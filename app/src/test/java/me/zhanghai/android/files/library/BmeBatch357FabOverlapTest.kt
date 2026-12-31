package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第357批：悬浮钮底部让位与底栏显隐纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch357FabOverlapTest {

    @Test fun fabBottomPaddingVisible() {
        // 可见取钮高加边距加间隙：56+16+16 -> 88（与主列表底部让位同口径）
        assertEquals(88, ResponsiveLayout.fabBottomPaddingDp(true, 56, 16, 16))
        // 自定义钮高 72：72+16+16 -> 104
        assertEquals(104, ResponsiveLayout.fabBottomPaddingDp(true, 72, 16, 16))
        // 边距负数按 0：56+0+16 -> 72
        assertEquals(72, ResponsiveLayout.fabBottomPaddingDp(true, 56, -4, 16))
        // 间隙负数按 0：56+16+0 -> 72
        assertEquals(72, ResponsiveLayout.fabBottomPaddingDp(true, 56, 16, -8))
    }

    @Test fun fabBottomPaddingInvisibleAndFallback() {
        // 不可见回 0 不留白（短列表与无钮时不占位）
        assertEquals(0, ResponsiveLayout.fabBottomPaddingDp(false, 56, 16, 16))
        assertEquals(0, ResponsiveLayout.fabBottomPaddingDp(false, 0, 0, 0))
        // 钮高非正回退默认 56：0+16+16 -> 88；负数同 -> 88
        assertEquals(88, ResponsiveLayout.fabBottomPaddingDp(true, 0, 16, 16))
        assertEquals(88, ResponsiveLayout.fabBottomPaddingDp(true, -10, 16, 16))
    }

    @Test fun speedDialVisibilityComplementsBottomBar() {
        // 底栏活跃隐藏拨盘、底栏收起恢复显示（互补不共存）
        assertFalse(ResponsiveLayout.speedDialVisibleWhenBottomBar(true))
        assertTrue(ResponsiveLayout.speedDialVisibleWhenBottomBar(false))
    }

    @Test fun fabBottomBarOverlapClamped() {
        // 底栏 56 边距 16：56-16 -> 40（未超钮高 56 原样）
        assertEquals(40, ResponsiveLayout.fabBottomBarOverlapDp(56, 56, 16))
        // 底栏 0 或不高于边距回 0：0-16 -> 0；16-16 -> 0
        assertEquals(0, ResponsiveLayout.fabBottomBarOverlapDp(0, 56, 16))
        assertEquals(0, ResponsiveLayout.fabBottomBarOverlapDp(16, 56, 16))
        // 超高底栏钳到钮高：200-16=184 -> 56
        assertEquals(56, ResponsiveLayout.fabBottomBarOverlapDp(200, 56, 16))
        // 钮高非正回退 56 后钳制：底栏 56 边距 16 钮高 0 -> 40；底栏 200 -> 56
        assertEquals(40, ResponsiveLayout.fabBottomBarOverlapDp(56, 0, 16))
        assertEquals(56, ResponsiveLayout.fabBottomBarOverlapDp(200, 0, 16))
        // 负数底栏与负数边距钳 0：-10 -> 0；边距 -4 按 0：底栏 56 -> 56
        assertEquals(0, ResponsiveLayout.fabBottomBarOverlapDp(-10, 56, 16))
        assertEquals(56, ResponsiveLayout.fabBottomBarOverlapDp(56, 56, -4))
    }
}
