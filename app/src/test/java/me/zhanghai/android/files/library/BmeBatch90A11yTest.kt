package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch90A11yTest {

    @Test fun optionLabelRules() {
        assertEquals("大（当前）", A11yLabels.optionLabel("大", true))
        assertEquals("大", A11yLabels.optionLabel("大", false))
        assertEquals("（当前）", A11yLabels.optionLabel("", true))
    }

    @Test fun moreLabelsCarryObject() {
        assertEquals("更多选项：三体", A11yLabels.itemMoreLabel("三体"))
        assertEquals("更多选项：三体", A11yLabels.itemMoreLabel(" 三体 "))
        assertEquals("更多选项", A11yLabels.itemMoreLabel(""))
        assertEquals("更多选项", A11yLabels.itemMoreLabel(null))
        assertEquals("更多选项", A11yLabels.itemMoreLabel("   "))
        assertEquals("分组更多选项：科幻", A11yLabels.groupMoreLabel("科幻"))
        assertEquals("分组更多选项", A11yLabels.groupMoreLabel(null))
        assertEquals("更多选项：a.bin", A11yLabels.vaultNodeMoreLabel("a.bin"))
        assertEquals("更多选项", A11yLabels.vaultNodeMoreLabel(""))
    }

    @Test fun episodeLineRules() {
        assertEquals("正在播放：第1集：第一集标题", A11yLabels.episodeLine(0, "第一集标题", true))
        assertEquals("第2集：第二集标题", A11yLabels.episodeLine(1, "第二集标题", false))
        assertEquals("第3集", A11yLabels.episodeLine(2, "", false))
        assertEquals("正在播放：第3集", A11yLabels.episodeLine(2, "  ", true))
    }

    @Test fun ratingStarLabelRules() {
        assertEquals("3 星", A11yLabels.ratingStarLabel(3, 0))
        assertEquals("3 星，当前评分 5 星", A11yLabels.ratingStarLabel(3, 5))
        assertEquals("1 星，当前评分 1 星", A11yLabels.ratingStarLabel(1, 1))
        // 越界当前评分钳制 0..5
        assertEquals("2 星，当前评分 5 星", A11yLabels.ratingStarLabel(2, 99))
        assertEquals("2 星", A11yLabels.ratingStarLabel(2, -3))
    }

    @Test fun vaultNodeLabelRules() {
        assertEquals("文件夹：照片，已置顶", A11yLabels.vaultNodeLabel(" 照片 ", true, true))
        assertEquals("文件夹：照片", A11yLabels.vaultNodeLabel("照片", true, false))
        assertEquals("a.txt，已置顶", A11yLabels.vaultNodeLabel("a.txt", false, true))
        assertEquals("a.txt", A11yLabels.vaultNodeLabel("a.txt", false, false))
    }
}
