package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch460NovelSettingsUiTest {

    @Test fun stepEndAtBothEnds() {
        // LetterSpacing 6 levels: index 0 is min, index 5 is max
        assertTrue(NovelTopInfo.stepIndexIsMin460(0, 6))
        assertFalse(NovelTopInfo.stepIndexIsMin460(1, 6))
        assertTrue(NovelTopInfo.stepIndexIsMax460(5, 6))
        assertFalse(NovelTopInfo.stepIndexIsMax460(4, 6))
        // middle index is neither end
        assertFalse(NovelTopInfo.stepIndexIsMin460(3, 6))
        assertFalse(NovelTopInfo.stepIndexIsMax460(3, 6))
        // three-level option: index 2 of 3 is max, index 0 is min
        assertTrue(NovelTopInfo.stepIndexIsMax460(2, 3))
        assertTrue(NovelTopInfo.stepIndexIsMin460(0, 3))
        // single level: both min and max true, both steppers disabled
        assertTrue(NovelTopInfo.stepIndexIsMin460(0, 1))
        assertTrue(NovelTopInfo.stepIndexIsMax460(0, 1))
        // non-positive count never disables: guards against bad restore data
        assertFalse(NovelTopInfo.stepIndexIsMin460(0, 0))
        assertFalse(NovelTopInfo.stepIndexIsMax460(0, 0))
        assertFalse(NovelTopInfo.stepIndexIsMin460(0, -3))
        assertFalse(NovelTopInfo.stepIndexIsMax460(0, -3))
        // out-of-range index clamps to nearest end
        assertTrue(NovelTopInfo.stepIndexIsMin460(-1, 6))
        assertTrue(NovelTopInfo.stepIndexIsMax460(99, 6))
    }

    @Test fun stepEndMatchesRealOptionCounts() {
        // spot-check real档位总数 wiring used by the panel rows
        assertEquals(6, LetterSpacing.LEVELS.size)
        assertEquals(5, ParagraphSpacing.LEVELS_DP.size)
        assertEquals(4, NovelSideMargin.LEVELS_DP.size)
        assertEquals(4, NovelFontWeight.LABELS.size)
        assertEquals(4, ReadingSpeed.VALUES_CPM.size)
        assertEquals(3, NovelTopBarFontSize.LABELS.size)
        assertEquals(3, SearchResultFontSize.LABELS.size)
        assertEquals(3, NovelBookmarkFontSize.LABELS.size)
        assertEquals(3, NovelBarFontSize.LABELS.size)
        assertEquals(3, TocRowHeight.LABELS.size)
        assertEquals(3, NovelSettingRowHeight.LABELS.size)
        assertEquals(4, TocFontSize.LABELS.size)
    }

    @Test fun toggleStateWording() {
        assertEquals("已选中", NovelTopInfo.toggleStateDescription460(true))
        assertEquals("未选中", NovelTopInfo.toggleStateDescription460(false))
        // regression: enum-row wording from batch 395 stays aligned
        assertEquals("已选中", NovelTopInfo.optionStateDescription395(true))
        assertEquals("未选中", NovelTopInfo.optionStateDescription395(false))
        assertEquals("✓ 跟随系统", NovelTopInfo.optionText395("跟随系统", true))
    }

    @Test fun panelRowLabelWidthRegression() {
        // batch 395 short-label floor and long-label widths unchanged; renamed panel row label widens to 4 chars
        assertEquals(52, NovelTopInfo.labelWidthDp395("行高"))
        assertEquals(64, NovelTopInfo.labelWidthDp395("面板行高"))
        assertEquals(96, NovelTopInfo.labelWidthDp395("搜索结果字号"))
    }
}
