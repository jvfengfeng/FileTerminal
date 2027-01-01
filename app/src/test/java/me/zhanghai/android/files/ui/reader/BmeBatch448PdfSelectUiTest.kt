package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch448PdfSelectUiTest {
    @Test fun onOffState() {
        assertEquals("已开", PdfPageJump.settingsOnOffStateDesc448(true))
        assertEquals("已关", PdfPageJump.settingsOnOffStateDesc448(false))
        assertEquals("夜间反色已开", PdfFitNight415.nightStateDesc415(true))
    }
    @Test fun textHintByScope() {
        assertEquals("保险箱 PDF 禁止提取文本，页面文字不可选不可复制。", PdfPageJump.textSelectHint448(true))
        assertEquals("所用 PDF 库无页面文本提取接口，页面文字不可选不可复制；双指缩放与双击缩放可用。", PdfPageJump.textSelectHint448(false))
    }
    @Test fun copyGateUnchanged() {
        assertEquals(false, PdfTextCopy.canCopy("v:abc", "hello"))
        assertEquals(true, PdfTextCopy.canCopy("f:/x.pdf", "hello"))
        assertEquals("hello", PdfTextCopy.textToCopy("f:/x.pdf", " hello "))
    }
}

