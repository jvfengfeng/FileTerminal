package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** B436 text editor find/replace-adjacent UI pure logic. Hand recomputed. */
class BmeBatch436TextEditorUiTest {

    @Test fun subtitleCapKeepsStateTail() {
        assertEquals("UTF-8", TextEncodingRules.subtitleWithCap436("UTF-8", "ready", false))
        assertEquals(5, TextEncodingRules.subtitleWithCap436("UTF-8", "ready", false).length)
        assertEquals("UTF-8 · 正在保存 · 未保存", TextEncodingRules.subtitleWithCap436("UTF-8", "running", true))
        assertEquals(18, TextEncodingRules.subtitleWithCap436("UTF-8", "running", true).length)
        assertEquals("GBK · 保存失败 · 未保存", TextEncodingRules.subtitleWithCap436("GBK", "error", true))
        assertEquals("windows-31j · 正在保存 · 未保存", TextEncodingRules.subtitleWithCap436("windows-31j", "running", true))
        assertEquals(24, TextEncodingRules.subtitleWithCap436("windows-31j", "running", true).length)
        // CI #642：虚构编码名经 charsetOrDefault 回退 UTF-8（未知名先规范化），
        // 改用 JDK 真实长规范名 x-windows-iso2022jp（19 字）才进截断分支：后 10 字加状态尾段共 24 字
        val capped = TextEncodingRules.subtitleWithCap436("x-windows-iso2022jp", "running", true)
        assertEquals("\u2026-iso2022jp · 正在保存 · 未保存", capped)
        assertEquals(24, capped.length)
        assertTrue(capped.endsWith("· 未保存"))
    }

    @Test fun currentLineAndGutterLabel() {
        val starts = listOf(0, 5, 11)
        assertEquals(-1, TextEncodingRules.currentLineOf436(3, emptyList()))
        assertEquals(0, TextEncodingRules.currentLineOf436(-3, starts))
        assertEquals(0, TextEncodingRules.currentLineOf436(0, starts))
        assertEquals(0, TextEncodingRules.currentLineOf436(4, starts))
        assertEquals(1, TextEncodingRules.currentLineOf436(5, starts))
        assertEquals(1, TextEncodingRules.currentLineOf436(10, starts))
        assertEquals(2, TextEncodingRules.currentLineOf436(11, starts))
        assertEquals(2, TextEncodingRules.currentLineOf436(99, starts))
        assertEquals("\u25cf 12", TextEncodingRules.gutterLabel436(12, true))
        assertEquals(4, TextEncodingRules.gutterLabel436(12, true).length)
        assertEquals("12", TextEncodingRules.gutterLabel436(12, false))
        assertEquals("\u25cf 1", TextEncodingRules.gutterLabel436(1, true))
    }

    @Test fun searchNoHitCapsLongKeyword() {
        assertEquals("没有找到「abc」", TextEncodingRules.searchNoHitText436("abc"))
        assertEquals(9, TextEncodingRules.searchNoHitText436("abc").length)
        assertEquals("没有找到「abc」", TextEncodingRules.searchNoHitText436("  abc  "))
        assertEquals("没有找到「" + "x".repeat(40) + "」", TextEncodingRules.searchNoHitText436("x".repeat(40)))
        assertEquals(46, TextEncodingRules.searchNoHitText436("x".repeat(40)).length)
        val capped41 = TextEncodingRules.searchNoHitText436("y".repeat(41))
        assertEquals("没有找到「" + "y".repeat(39) + "\u2026」", capped41)
        assertEquals(46, capped41.length)
        assertEquals("没有找到「」", TextEncodingRules.searchNoHitText436(null))
        assertEquals("没有找到「」", TextEncodingRules.searchNoHitText436(""))
        assertEquals(6, TextEncodingRules.searchNoHitText436(null).length)
    }

    @Test fun errorShortTextEllipsisAndRegressions() {
        val longMessage = "错".repeat(100)
        val truncated = TextEncodingRules.errorShortText(IOException(longMessage))
        assertEquals(80, truncated.length)
        assertEquals(longMessage.substring(0, 79) + "\u2026", truncated)
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("UTF-8"))
        assertEquals("UTF-8 · 正在保存 · 未保存", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "running", true))
        assertEquals("解码失败", TextEncodingRules.errorShortText(IOException("解码失败")))
        assertTrue(TextEncodingRules.highlightUsesOpaque390())
    }
}
