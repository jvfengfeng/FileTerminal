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
        // 第220批归一与后端口径核对：本函数判定的是剪贴板归一后的候选名（调用方仍以 VaultManager 为准），
        // 后端真实口径为 VaultBatchRename.isValidName / VaultManager.rename 对归一名再判（非空、非 "."/"..",
        // 无 '/' 与 '\\'、无 <0x20 控制字符、UTF-8 ≤255 字节）。全角空格折半角后：纯全角归一为空不可接受，
        // 内部全角折为单个半角可接受；首尾全角 trim 后为 "." 属保留名不可接受，均与后端对归一名的判定一致。
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("\u3000\u3000"))
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("a\u3000b.txt"))
        assertFalse(ClipboardPasteRules.isVaultNameAcceptable("\u3000.\u3000"))
        // 第220批同步旧断言：截断改为按 UTF-8 字节（原按字符截 255），三字节中文 86 字归一截为 85 字 = 255 字节，
        // 归一名通过后端 ≤255 字节判定故可接受（原字符截断时候选仍 258 字节不可接受，旧断言已过时）；85 字本即达限可接受。
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("中".repeat(86)))
        assertTrue(ClipboardPasteRules.isVaultNameAcceptable("中".repeat(85)))
    }

    @Test fun hasReadableTextNeedsBoth() {
        assertTrue(ClipboardPasteRules.hasReadableText(true, true))
        assertFalse(ClipboardPasteRules.hasReadableText(true, false))
        assertFalse(ClipboardPasteRules.hasReadableText(false, true))
        assertFalse(ClipboardPasteRules.hasReadableText(false, false))
    }
}
