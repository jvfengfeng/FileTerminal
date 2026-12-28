package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch159ClipboardPasteTest {

    @Test fun singleLineCollapsesWhitespace() {
        // 制表/换行折为空格并压缩连续空白、去首尾
        assertEquals("a b c", ClipboardPasteRules.toSingleLineName("a\tb\nc"))
        assertEquals("a b", ClipboardPasteRules.toSingleLineName("  a   \r\n  b  "))
        // 正常内部单个空格保留
        assertEquals("我的 文件", ClipboardPasteRules.toSingleLineName("我的 文件"))
        // 纯空白与空值归一空串
        assertEquals("", ClipboardPasteRules.toSingleLineName(" \t\n "))
        assertEquals("", ClipboardPasteRules.toSingleLineName(null))
        assertEquals("", ClipboardPasteRules.toSingleLineName(""))
        // 无空白原样
        assertEquals("report.txt", ClipboardPasteRules.toSingleLineName("report.txt"))
    }

    @Test fun singleLineTruncatesLong() {
        val long260 = "x".repeat(260)
        val out = ClipboardPasteRules.toSingleLineName(long260)
        assertEquals(255, out.length)
        assertEquals(255, ClipboardPasteRules.MAX_PASTED_NAME_CHARS)
        // 恰 255 不截
        val exact255 = "y".repeat(255)
        assertEquals(exact255, ClipboardPasteRules.toSingleLineName(exact255))
        // 截断后首尾仍为 x
        assertEquals("x", out.substring(0, 1))
        assertEquals("x", out.substring(254, 255))
    }

    @Test fun usableNameJudgment() {
        assertTrue(ClipboardPasteRules.isUsableName("report.txt"))
        // 纯空白不可用
        assertFalse(ClipboardPasteRules.isUsableName("  \n  "))
        assertFalse(ClipboardPasteRules.isUsableName(null))
        assertFalse(ClipboardPasteRules.isUsableName(""))
        // 非空白控制字符（如 BEL 0x07）残留不可用
        assertFalse(ClipboardPasteRules.isUsableName("a\u0007b"))
        // 折叠后可用
        assertTrue(ClipboardPasteRules.isUsableName("a\nb"))
    }

    @Test fun vaultNameAcceptableMirrorsBackend() {
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("report.txt"))
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("a\nb.txt"))
        // 保留名与分隔符不可接受（与 VaultManager.rename 补齐后口径一致）
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("."))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable(".."))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("a/b"))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("a\\b"))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable(""))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("a\u0007b"))
        // 三字节中文 86 字 = 258 字节超 255 上限不可接受；85 字 = 255 字节可接受
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("中".repeat(86)))
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("中".repeat(85)))
    }

    @Test fun hasReadableTextNeedsBoth() {
        assertTrue(ClipboardPasteRules.hasReadableText(true, true))
        assertFalse(ClipboardPasteRules.hasReadableText(true, false))
        assertFalse(ClipboardPasteRules.hasReadableText(false, true))
        assertFalse(ClipboardPasteRules.hasReadableText(false, false))
    }
}
