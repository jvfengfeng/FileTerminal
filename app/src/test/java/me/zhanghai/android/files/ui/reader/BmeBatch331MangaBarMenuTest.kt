package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第331批 漫画阅读器顶底栏与模式菜单 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch331MangaBarMenuTest {

    @Test fun pageFailureTextVariants() {
        // 有原因拼「头：原因并去首尾空白」；无原因或空白只显头；负页码钳第 1 页
        assertEquals("第 3 页加载失败：读取失败", ReaderPageLine.pageFailureText(2, "读取失败"))
        assertEquals("第 3 页加载失败", ReaderPageLine.pageFailureText(2, null))
        assertEquals("第 3 页加载失败", ReaderPageLine.pageFailureText(2, "  "))
        assertEquals("第 1 页加载失败：坏图", ReaderPageLine.pageFailureText(0, " 坏图 "))
        assertEquals("第 1 页加载失败", ReaderPageLine.pageFailureText(-5, null))
    }

    @Test fun settingRowScrollGate331() {
        // 标签 84 加控件超面板宽才横滑；面板宽 0 不滑；负内容不滑
        assertTrue(ReaderPageLine.shouldScrollSettingRow331(500, 360))
        assertFalse(ReaderPageLine.shouldScrollSettingRow331(360, 360))
        assertFalse(ReaderPageLine.shouldScrollSettingRow331(300, 360))
        assertFalse(ReaderPageLine.shouldScrollSettingRow331(500, 0))
        assertFalse(ReaderPageLine.shouldScrollSettingRow331(-5, 360))
    }

    @Test fun modeLabelRegression() {
        // 第236/266批回归：三档文案与面板抑制门控不变
        assertEquals("单页", ReaderPageLine.modeLabel(0))
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
        assertEquals("单页", ReaderPageLine.modeLabel(9))
        assertTrue(ReaderPageLine.shouldShowModeLabel(1, false))
        assertFalse(ReaderPageLine.shouldShowModeLabel(1, true))
    }

    @Test fun lastPageLineRegression() {
        // 第266批回归：非末页原样、末页只留页码、空串透传
        assertEquals("2 / 5 · 剩余约 1 分钟", ReaderPageLine.lastPageLine(1, 5, "2 / 5 · 剩余约 1 分钟"))
        assertEquals("5 / 5", ReaderPageLine.lastPageLine(4, 5, "5 / 5 · 剩余约 0 分钟"))
        assertEquals("", ReaderPageLine.lastPageLine(0, 0, ""))
    }
}
