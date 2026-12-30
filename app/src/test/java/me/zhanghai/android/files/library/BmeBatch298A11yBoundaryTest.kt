package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch298A11yBoundaryTest {

    @Test fun optionGroupLabelCases() {
        // 手工核算：两段都非空拼成句，单段空时只读非空段，首尾空白先裁剪
        assertEquals("圆角选项，当前为中", A11yLabels.optionGroupLabel("圆角", "中"))
        assertEquals("封面圆角选项，当前为大", A11yLabels.optionGroupLabel("封面圆角", "大"))
        assertEquals("小", A11yLabels.optionGroupLabel("", "小"))
        assertEquals("圆角", A11yLabels.optionGroupLabel("圆角", "  "))
        assertEquals("网格间距选项，当前为中", A11yLabels.optionGroupLabel(" 网格间距 ", "中"))
        assertEquals("", A11yLabels.optionGroupLabel("", ""))
    }

    @Test fun optionAndRatingRegression() {
        // 手工核算：档位按钮已选加当前标记，未选原样；评分星带当前总评；保险箱行点明类型与置顶
        assertEquals("大（当前）", A11yLabels.optionButtonLabel("网格标题字号", "大", true))
        assertEquals("大", A11yLabels.optionButtonLabel("网格标题字号", "大", false))
        assertEquals("大（当前）", A11yLabels.optionLabel("大", true))
        assertEquals("3 星，当前评分 2 星", A11yLabels.ratingStarLabel(3, 2))
        assertEquals("4 星", A11yLabels.ratingStarLabel(4, 0))
        assertEquals("3 星，当前评分 5 星", A11yLabels.ratingStarLabel(3, 9))
        assertEquals("文件夹：相册，已置顶", A11yLabels.vaultNodeLabel("相册", true, true))
    }
}
