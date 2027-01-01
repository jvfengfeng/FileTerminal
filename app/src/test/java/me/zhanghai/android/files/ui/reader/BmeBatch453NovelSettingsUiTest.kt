package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第453批 小说阅读器阅读设置面板 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch453NovelSettingsUiTest {

    @Test fun backgroundLabelWidth() {
        // 短标签保旧宽下限52：背景2字*16=32钳52
        assertEquals(52, NovelTopInfo.backgroundLabelWidthDp453("背景"))
        assertEquals(32, "背景".length * 16)
        // 长注记8字*16=128钳128（旧固定104每字预算不足必折行截断，本批按字数给足128）
        assertEquals(8, "背景（建议夜间）".length)
        assertEquals(128, NovelTopInfo.backgroundLabelWidthDp453("背景（建议夜间）"))
        // 空回下限52；超长钳128不无限拉宽
        assertEquals(52, NovelTopInfo.backgroundLabelWidthDp453(""))
        assertEquals(128, NovelTopInfo.backgroundLabelWidthDp453("背景（建议夜间）背景（建议夜间）"))
    }

    @Test fun selectedUsesTitleColor() {
        // 选中回真走阅读色板标题色，未选回假走正文色（两态逐字锁定）
        assertEquals(true, NovelTopInfo.useTitleColorForSelected453(true))
        assertEquals(false, NovelTopInfo.useTitleColorForSelected453(false))
    }

    @Test fun existingRegression() {
        // 第395批标签列宽与选中文案回归不变；第416批自动滚动三态文案回归不变
        assertEquals(52, NovelTopInfo.labelWidthDp395("字号"))
        assertEquals(96, NovelTopInfo.labelWidthDp395("搜索结果字号"))
        assertEquals("✓ 跟随系统", NovelTopInfo.optionText395("跟随系统", true))
        assertEquals("开启", AutoScrollSettings.toggleLabel416(true, false))
        assertEquals("自动滚动已暂停", AutoScrollSettings.stateDescription416(true, true))
    }
}
