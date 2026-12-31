package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

// 第356批：快速滚动拇指轨留白与气泡文案纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch356FastScrollTest {

    @Test fun thumbInsetOnlyWhenLongList() {
        // 项数不足阈值 20 回 0 不留白：19 -> 0；0 -> 0；负数 -> 0
        assertEquals(0, ResponsiveLayout.fastScrollThumbInsetDp(19, 8))
        assertEquals(0, ResponsiveLayout.fastScrollThumbInsetDp(0, 8))
        assertEquals(0, ResponsiveLayout.fastScrollThumbInsetDp(-5, 8))
        // 达阈值与长列表取轨宽 8：20 -> 8；21 -> 8；500 -> 8
        assertEquals(8, ResponsiveLayout.fastScrollThumbInsetDp(20, 8))
        assertEquals(8, ResponsiveLayout.fastScrollThumbInsetDp(21, 8))
        assertEquals(8, ResponsiveLayout.fastScrollThumbInsetDp(500, 8))
    }

    @Test fun thumbInsetTrackWidthFallback() {
        // 自定义轨宽原样（达阈值时）：12 -> 12；轨宽非正回退默认 8：0 -> 8；负数 -> 8
        assertEquals(12, ResponsiveLayout.fastScrollThumbInsetDp(100, 12))
        assertEquals(8, ResponsiveLayout.fastScrollThumbInsetDp(100, 0))
        assertEquals(8, ResponsiveLayout.fastScrollThumbInsetDp(100, -3))
        // 短列表时轨宽参数不生效恒 0
        assertEquals(0, ResponsiveLayout.fastScrollThumbInsetDp(3, 12))
    }

    @Test fun popupTextForNameNormalizesFirstChar() {
        // 首字大写 ROOT：a -> A；apple -> A；Z 保持 Z；数字 9 -> 9；下划线保持
        assertEquals("A", ResponsiveLayout.popupTextForName("a"))
        assertEquals("A", ResponsiveLayout.popupTextForName("apple.txt"))
        assertEquals("Z", ResponsiveLayout.popupTextForName("Zebra"))
        assertEquals("9", ResponsiveLayout.popupTextForName("9lives"))
        assertEquals("_", ResponsiveLayout.popupTextForName("_hidden"))
        // 空回退空串不显气泡；CJK 首字保持原字（用 unicode 转义避免源码编码差异）
        assertEquals("", ResponsiveLayout.popupTextForName(""))
        assertEquals("\u6587", ResponsiveLayout.popupTextForName("\u6587\u4ef6.txt"))
    }
}
