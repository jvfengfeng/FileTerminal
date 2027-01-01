package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第395批 小说阅读器排版设置面板 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch395NovelPanelTest {

    @Test fun labelWidth() {
        // 短标签保旧宽52：字号2字*16=32钳52；三字*16=48钳52；四字*16=64
        assertEquals(52, NovelTopInfo.labelWidthDp395("字号"))
        assertEquals(52, NovelTopInfo.labelWidthDp395("字间距"))
        assertEquals(64, NovelTopInfo.labelWidthDp395("顶栏字号"))
        assertEquals(64, NovelTopInfo.labelWidthDp395("自动滚动"))
        // 六字标签：搜索结果字号/行高 6*16=96（旧52必折行）
        assertEquals(96, NovelTopInfo.labelWidthDp395("搜索结果字号"))
        assertEquals(96, NovelTopInfo.labelWidthDp395("搜索结果行高"))
        // 超长钳104：背景建议夜间8字*16=128钳104（渲染点固定104同口径）
        assertEquals(104, NovelTopInfo.labelWidthDp395("背景（建议夜间）"))
        assertEquals(52, NovelTopInfo.labelWidthDp395(""))
    }

    @Test fun optionTextAndState() {
        // 选中行首勾加原标签共6字（勾1+空格1+跟随系统4），未选原样4字
        assertEquals("✓ 跟随系统", NovelTopInfo.optionText395("跟随系统", true))
        assertEquals(6, NovelTopInfo.optionText395("跟随系统", true).length)
        assertEquals("跟随系统", NovelTopInfo.optionText395("跟随系统", false))
        assertEquals(4, NovelTopInfo.optionText395("跟随系统", false).length)
        // 朗读定时选中：勾+空格+朗读15分钟6字=8字
        assertEquals("✓ 朗读15分钟", NovelTopInfo.optionText395(TtsSleepTimer.label(TtsSleepTimer.MIN_15), true))
        assertEquals(8, NovelTopInfo.optionText395(TtsSleepTimer.label(TtsSleepTimer.MIN_15), true).length)
        assertEquals("已选中", NovelTopInfo.optionStateDescription395(true))
        assertEquals(3, NovelTopInfo.optionStateDescription395(true).length)
        assertEquals("未选中", NovelTopInfo.optionStateDescription395(false))
        assertEquals(3, NovelTopInfo.optionStateDescription395(false).length)
    }

    @Test fun existingRegression() {
        // 第330批横滑门控与提示抬高回归不变
        assertEquals(true, NovelTopInfo.shouldScrollSettingRow(500, 360))
        assertEquals(false, NovelTopInfo.shouldScrollSettingRow(360, 360))
        assertEquals(600, NovelTopInfo.hintBottomPaddingDp(true, 48, 520))
    }
}
