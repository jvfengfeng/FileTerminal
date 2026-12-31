package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第332批 PDF阅读器顶底栏与页码菜单 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch332PdfBarMenuTest {

    @Test fun measuredTopLineGate() {
        // 占用约460dp，标题保底96：宽屏保留、边界556保留、窄屏让位、0与负值让位
        assertTrue(PdfPageJump.shouldShowMeasuredTopLine332(800, 96))
        assertTrue(PdfPageJump.shouldShowMeasuredTopLine332(556, 96))
        assertFalse(PdfPageJump.shouldShowMeasuredTopLine332(555, 96))
        assertFalse(PdfPageJump.shouldShowMeasuredTopLine332(360, 96))
        assertFalse(PdfPageJump.shouldShowMeasuredTopLine332(0, 96))
        assertFalse(PdfPageJump.shouldShowMeasuredTopLine332(-10, 96))
    }

    @Test fun settingRowScrollGate332() {
        assertTrue(PdfPageJump.shouldScrollSettingRow332(500, 360))
        assertFalse(PdfPageJump.shouldScrollSettingRow332(360, 360))
        assertFalse(PdfPageJump.shouldScrollSettingRow332(300, 360))
        assertFalse(PdfPageJump.shouldScrollSettingRow332(500, 0))
        assertFalse(PdfPageJump.shouldScrollSettingRow332(-5, 360))
    }

    @Test fun directionLabelAndRestoreRegression() {
        // 既有口径回归：竖横标签、缺键默认纵向、切换对称
        assertEquals("纵向滚动", PdfScrollDirection.label(PdfScrollDirection.Direction.VERTICAL))
        assertEquals("横向翻页", PdfScrollDirection.label(PdfScrollDirection.Direction.HORIZONTAL))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.restore(false, true))
        assertEquals(PdfScrollDirection.Direction.HORIZONTAL, PdfScrollDirection.restore(true, true))
        assertEquals(PdfScrollDirection.Direction.VERTICAL, PdfScrollDirection.toggle(PdfScrollDirection.Direction.HORIZONTAL))
    }

    @Test fun pageJumpRegression() {
        // 第322批回归：可提交与钳制口径不变
        assertEquals(0, PdfPageJump.targetPage("1", 5))
        assertEquals(4, PdfPageJump.targetPage("99", 5))
        assertFalse(PdfPageJump.acceptsInput("", 5))
        assertFalse(PdfPageJump.acceptsInput("3", 0))
        assertEquals(1, PdfPageJump.displayPage(0, 0))
    }
}
