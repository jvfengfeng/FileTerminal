package me.zhanghai.android.files.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第213批：设置坏值回退纯逻辑单测（断言手工复算）。 */
class BmeBatch213SettingValueRulesTest {

    @Test fun enumOrdinalRestore() {
        // 合法序数原样；非数字、越界回默认；默认越界钳 0；count 为 0 回钳后默认
        assertEquals(1, SettingValueRules.restoreEnumOrdinal("1", 0, 5))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("0", 0, 5))
        assertEquals(4, SettingValueRules.restoreEnumOrdinal("4", 0, 5))
        assertEquals(2, SettingValueRules.restoreEnumOrdinal("abc", 2, 5))
        assertEquals(2, SettingValueRules.restoreEnumOrdinal(null, 2, 5))
        assertEquals(2, SettingValueRules.restoreEnumOrdinal("", 2, 5))
        assertEquals(1, SettingValueRules.restoreEnumOrdinal("5", 1, 5))
        assertEquals(1, SettingValueRules.restoreEnumOrdinal("-1", 1, 5))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("9", 9, 5))
        assertEquals(0, SettingValueRules.restoreEnumOrdinal("0", 0, 0))
    }

    @Test fun charsetFallback() {
        // 合法编码名原样命中；空白、未知、非法名回退 UTF-8
        assertEquals("UTF-8", SettingValueRules.charsetOrUtf8("UTF-8").name())
        assertEquals("GBK", SettingValueRules.charsetOrUtf8("GBK").name())
        assertEquals("UTF-8", SettingValueRules.charsetOrUtf8("  UTF-8  ").name())
        assertEquals("UTF-8", SettingValueRules.charsetOrUtf8("").name())
        assertEquals("UTF-8", SettingValueRules.charsetOrUtf8(null).name())
        assertEquals("UTF-8", SettingValueRules.charsetOrUtf8("NOT_A_CHARSET_XYZ").name())
    }
}
