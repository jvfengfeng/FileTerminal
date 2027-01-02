
package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第571批：PDF 阅读器文本选择与复制界面 UI 复查纯逻辑（手工核算）。
// 1) PdfPageJump.textSelectHintContentDescription571：设置面板提示行读屏整句（可见三行尾截不变）。
// 2) PdfPageJump.pdfPageAreaContentDescription571：阅读区不可选说明语义（仅语义不拦手势）。
// 既有口径回归：448 提示与开关态、PdfTextCopy 门禁与规范化、379 跳页入口、415 夜间文案。
// 底层库无页面文本提取 API（android-pdf-viewer 4.0.0，PdfTextCopy 核查结论），本批不虚构可选复制面。
class BmeBatch571PdfTextSelectUiTest {

    @Test fun hintReadout571() {
        // 读屏回 448 整句不截断：本地句尾缩放可用说明可达、保险箱句完整
        assertEquals("所用 PDF 库无页面文本提取接口，页面文字不可选不可复制；双指缩放与双击缩放可用。", PdfPageJump.textSelectHintContentDescription571(false))
        assertEquals("保险箱 PDF 禁止提取文本，页面文字不可选不可复制。", PdfPageJump.textSelectHintContentDescription571(true))
        // 与可见行同源同句（571 只补读屏不改文案本体）
        assertEquals(PdfPageJump.textSelectHint448(false), PdfPageJump.textSelectHintContentDescription571(false))
        assertEquals(PdfPageJump.textSelectHint448(true), PdfPageJump.textSelectHintContentDescription571(true))
    }

    @Test fun pageAreaDesc571() {
        // 阅读区说明：作用域分档、与 448 同词不另造原因（禁止提取/无接口）
        assertEquals("PDF 页面，保险箱禁止提取文本，页面文字不可选不可复制", PdfPageJump.pdfPageAreaContentDescription571(true))
        assertEquals("PDF 页面，所用 PDF 库无页面文本提取接口，页面文字不可选不可复制", PdfPageJump.pdfPageAreaContentDescription571(false))
    }

    @Test fun regression448_copyGate_379_415() {
        // 448：提示本体与开关态不变
        assertEquals("保险箱 PDF 禁止提取文本，页面文字不可选不可复制。", PdfPageJump.textSelectHint448(true))
        assertEquals("已开", PdfPageJump.settingsOnOffStateDesc448(true))
        assertEquals("已关", PdfPageJump.settingsOnOffStateDesc448(false))
        // PdfTextCopy：保险箱恒禁止、本地空文本不可复制、空白折叠规范化不变（571 不新增可选面）
        assertFalse(PdfTextCopy.canCopy("v:abc", "hello"))
        assertEquals(null, PdfTextCopy.textToCopy("v:abc", "hello"))
        assertFalse(PdfTextCopy.canCopy("f:/x.pdf", "   "))
        assertEquals(null, PdfTextCopy.textToCopy("f:/x.pdf", "   "))
        assertEquals("a b", PdfTextCopy.textToCopy("f:/x.pdf", " a\n\tb "))
        assertTrue(PdfTextCopy.canCopy("f:/x.pdf", "hello"))
        // 379：跳页入口门本体不变
        assertTrue(PdfPageJump.canOpenJump379(10, true))
        assertFalse(PdfPageJump.canOpenJump379(0, true))
        assertFalse(PdfPageJump.canOpenJump379(10, false))
        // 415：夜间文案本体不变
        assertEquals("夜间", PdfFitNight415.nightLabel415(true))
        assertEquals("夜间反色已关", PdfFitNight415.nightStateDesc415(false))
    }
}
