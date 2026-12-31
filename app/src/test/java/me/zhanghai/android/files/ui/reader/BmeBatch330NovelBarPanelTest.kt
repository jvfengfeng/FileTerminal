package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第330批 小说阅读器顶底栏与目录设置面板 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch330NovelBarPanelTest {

    @Test fun residentTopKeepGate() {
        // 常驻占用约480dp，标题保底72：宽屏保留、窄屏收起
        assertTrue(NovelTopInfo.shouldKeepResidentTopIcons(800, 72))
        assertTrue(NovelTopInfo.shouldKeepResidentTopIcons(552, 72))
        assertFalse(NovelTopInfo.shouldKeepResidentTopIcons(551, 72))
        assertFalse(NovelTopInfo.shouldKeepResidentTopIcons(360, 72))
        assertFalse(NovelTopInfo.shouldKeepResidentTopIcons(0, 72))
        assertFalse(NovelTopInfo.shouldKeepResidentTopIcons(-10, 72))
    }

    @Test fun narrowOverflowLabels() {
        assertEquals(listOf("记笔记", "全文搜索"), NovelTopInfo.narrowOverflowLabels())
    }

    @Test fun settingRowScrollGate() {
        // 内容超面板宽才横滑；面板宽为0不滑（无可用宽时原样）
        assertTrue(NovelTopInfo.shouldScrollSettingRow(500, 360))
        assertFalse(NovelTopInfo.shouldScrollSettingRow(360, 360))
        assertFalse(NovelTopInfo.shouldScrollSettingRow(300, 360))
        assertFalse(NovelTopInfo.shouldScrollSettingRow(500, 0))
        assertFalse(NovelTopInfo.shouldScrollSettingRow(-5, 360))
    }

    @Test fun topSubtitleGateRegression() {
        // 第265批回归：正文在屏抑制副行、滚出恢复、提示期抑制
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", true, false))
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", false, false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("第一章", "第一章", false, false))
    }
}
