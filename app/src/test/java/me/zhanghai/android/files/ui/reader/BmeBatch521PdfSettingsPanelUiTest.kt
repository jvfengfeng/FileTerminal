package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第521批：PDF 阅读器设置面板纯逻辑（手工核算）。
// 1) 步进钮端点禁用与读屏：8 行档位步进（页边距/顶栏字号/大纲字号/书签字号/书签行高/页码字号/行高/每页时长）
//    与漫画 519 同源复用（ReaderPageLine.mangaStep*，总量取各对象真实集合大小）；页间距为 normalize 连续值步进，端点走 521。
// 2) 枚举钮选中读屏：滚动方向/休息提醒/亮度三组接 pdfOptionStateDesc521，与页面适应组 415 selected 同口径。
// 既有口径回归：415 夜间/适配、448 开关读屏、379 跳页闸、388 跳页标签、332 横滑门、PdfReaderPrefsLogic normalize。
class BmeBatch521PdfSettingsPanelUiTest {

    @Test fun optionStateDesc521() {
        assertEquals("已选中", PdfPageJump.pdfOptionStateDesc521(true))
        assertEquals("未选中", PdfPageJump.pdfOptionStateDesc521(false))
        // 与 NovelTopInfo 395/460 同词
        assertEquals(NovelTopInfo.optionStateDescription395(true), PdfPageJump.pdfOptionStateDesc521(true))
        assertEquals(NovelTopInfo.toggleStateDescription460(false), PdfPageJump.pdfOptionStateDesc521(false))
    }

    @Test fun spacingEndpoints521() {
        // 下端 0：减小端真、增大端假（含负值钳端）
        assertTrue(PdfPageJump.pdfSpacingIsMin521(0))
        assertFalse(PdfPageJump.pdfSpacingIsMax521(0))
        assertTrue(PdfPageJump.pdfSpacingIsMin521(-9))
        // 中值两端皆假
        assertFalse(PdfPageJump.pdfSpacingIsMin521(16))
        assertFalse(PdfPageJump.pdfSpacingIsMax521(16))
        assertFalse(PdfPageJump.pdfSpacingIsMin521(2))
        assertFalse(PdfPageJump.pdfSpacingIsMax521(30))
        // 上端 32：增大端真（含超界钳端）
        assertTrue(PdfPageJump.pdfSpacingIsMax521(32))
        assertTrue(PdfPageJump.pdfSpacingIsMax521(99))
        assertFalse(PdfPageJump.pdfSpacingIsMin521(32))
        // 与 normalize 钳制同界
        assertEquals(0, PdfReaderPrefsLogic.normalize(PdfReaderSettings(spacing = -2)).spacing)
        assertEquals(32, PdfReaderPrefsLogic.normalize(PdfReaderSettings(spacing = 40)).spacing)
    }

    @Test fun stepEndpointsReuse519() {
        // 8 行档位总数真实值（接线禁硬编码猜值）
        assertEquals(4, PdfPageMargin.LEVELS_DP.size)
        assertEquals(3, PdfTopBarFontSize.LABELS.size)
        assertEquals(3, PdfOutlineFontSize.LABELS.size)
        assertEquals(3, PdfBookmarkFontSize.LABELS.size)
        assertEquals(3, PdfBookmarkRowHeight.LABELS.size)
        assertEquals(3, PdfPageLabelSize.LABELS.size)
        assertEquals(3, PdfSettingRowHeight.LABELS.size)
        assertEquals(4, PdfReadingTime.VALUES_SEC_PER_PAGE.size)
        // 端点与读屏走 519 同源（首档减小端、末档增大端、读屏拼行标签+当前值+端点后缀）
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, PdfPageMargin.LEVELS_DP.size))
        assertTrue(ReaderPageLine.mangaStepIsMax519(3, PdfPageMargin.LEVELS_DP.size))
        assertEquals("页边距增大，当前24dp（已是最大）", ReaderPageLine.mangaStepButtonLabel519("页边距", 1, PdfPageMargin.label(3), false, true))
        assertEquals("页间距减小，当前0（已是最小）", ReaderPageLine.mangaStepButtonLabel519("页间距", -1, "0", true, false))
    }

    @Test fun regression415_448_379_388_332() {
        assertEquals("夜间", PdfFitNight415.nightLabel415(true))
        assertEquals("● 适应宽度", PdfFitNight415.fitOptionText415(0, true))
        assertEquals("已开", PdfPageJump.settingsOnOffStateDesc448(true))
        assertEquals("已关", PdfPageJump.settingsOnOffStateDesc448(false))
        assertTrue(PdfPageJump.canOpenJump379(10, true))
        assertFalse(PdfPageJump.jumpConfirmEnabled379("", 10, false))
        assertEquals("页码（1..30）", PdfPageJump.jumpFieldLabel388(30))
        assertTrue(PdfPageJump.shouldScrollSettingRow332(400, 200))
        assertFalse(PdfPageJump.shouldScrollSettingRow332(200, 400))
    }
}
