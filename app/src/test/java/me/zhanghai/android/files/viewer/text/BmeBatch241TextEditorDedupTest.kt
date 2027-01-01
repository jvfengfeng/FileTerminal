package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BmeBatch241TextEditorDedupTest {

    @Test fun displayTitleTruncatesLongNames() {
        // 短名原样，未改无星、已改带星
        assertEquals("notes.txt", TextEncodingRules.displayTitle("notes.txt", false))
        assertEquals("*notes.txt", TextEncodingRules.displayTitle("notes.txt", true))
        // 空名：未改空串、已改单星
        assertEquals("", TextEncodingRules.displayTitle(null, false))
        assertEquals("*", TextEncodingRules.displayTitle("", true))
        // 恰 28 字不截断（无星）
        val exact28 = "a".repeat(28)
        assertEquals(exact28, TextEncodingRules.displayTitle(exact28, false))
        // 29 字无扩展名截断：省略号 1 字加前 27 字，总长 28
        val long29 = "a".repeat(29)
        val cut29 = TextEncodingRules.displayTitle(long29, false)
        assertEquals(28, cut29.length)
        assertEquals("\u2026" + "a".repeat(27), cut29)
        // 长名带短扩展名保留后缀：名 40 字符 "<30个b>.txt"，扩展名 4 字（含点），
        // 未改：headBudget = 28 - 0 - 1 - 4 = 23，标题 = 省略号 + 23 个 b + .txt（q=4），总长 28
        val longName = "b".repeat(30) + ".txt"
        val cutLong = TextEncodingRules.displayTitle(longName, false)
        assertEquals("\u2026" + "b".repeat(23) + ".txt", cutLong)
        assertEquals(28, cutLong.length)
        assertTrue(cutLong.endsWith(".txt"))
        // 已改带星同名：headBudget = 28 - 1 - 1 - 4 = 22，标题 = 星 + 省略号 + 22 个 b + .txt，总长 28
        val cutChanged = TextEncodingRules.displayTitle(longName, true)
        assertEquals("*\u2026" + "b".repeat(22) + ".txt", cutChanged)
        assertEquals(28, cutChanged.length)
        // 超长扩展名（超 9 字）不保留后缀，只保留前段
        val longExt = "c".repeat(30) + ".verylongextension"
        val cutExt = TextEncodingRules.displayTitle(longExt, false)
        assertEquals(28, cutExt.length)
        assertTrue(cutExt.startsWith("\u2026"))
        // 首尾空白先 trim
        assertEquals("notes.txt", TextEncodingRules.displayTitle("  notes.txt  ", false))
    }

    @Test fun subtitleAndErrorShortText() {
        // 编码副标题：规范名原样，未知名回退 UTF-8，空回退 UTF-8
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("UTF-8"))
        assertEquals("GBK", TextEncodingRules.subtitleLine("GBK"))
        assertEquals("UTF-16LE", TextEncodingRules.subtitleLine("UTF-16LE"))
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("UTF8"))
        assertEquals("UTF-8", TextEncodingRules.subtitleLine(null))
        assertEquals("UTF-8", TextEncodingRules.subtitleLine(""))
        assertEquals("UTF-8", TextEncodingRules.subtitleLine("no-such-charset-xyz"))
        // 错误短文案：空异常与无消息与首行与长路径末段与截断（同第240批口径）
        assertEquals("文件打开失败", TextEncodingRules.errorShortText(null))
        assertEquals("IOException", TextEncodingRules.errorShortText(IOException()))
        assertEquals("解码失败", TextEncodingRules.errorShortText(IOException("解码失败")))
        assertEquals("data.txt 打开失败", TextEncodingRules.errorShortText(IOException("/storage/emulated/0/Download/data.txt 打开失败")))
        assertEquals("第一行错误", TextEncodingRules.errorShortText(IOException("第一行错误\n第二行堆栈")))
        val longMessage = "错".repeat(100)
        val truncated = TextEncodingRules.errorShortText(IOException(longMessage))
        assertEquals(80, truncated.length)
        // B436：超 80 字改为 79 字加省略号共 80 字，截断处可辨
        assertEquals(longMessage.substring(0, 79) + "\u2026", truncated)
        // 既有 canonical 与 tooLarge 口径复核
        assertEquals("UTF-8", TextEncodingRules.canonicalCharsetName("UTF8"))
        assertEquals("文件过大（2097152 字节），超过编辑上限 1048576 字节，无法打开编辑", TextEncodingRules.tooLargeMessage(2097152L, 1048576L))
        // 既有第151批解码口径复核：detect 与 decode 同源不变
        assertEquals("UTF-8", TextEncodingRules.detectCharsetName("hello".toByteArray(Charsets.UTF_8)))
        assertEquals("hello", TextEncodingRules.decodeBytes("hello".toByteArray(Charsets.UTF_8), "UTF-8"))
    }
}
