package me.zhanghai.android.files.util

import me.zhanghai.android.files.vault.VaultImportCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第220批：新建与重命名名称边界纯逻辑单测（断言手工复算）。
 *  全角空格记为 U+3000：归一半角后纯全角名 trim 为空判无效，内部全角折为单个半角；
 *  反斜杠与斜杠同为分隔无效；三字节字每字 3 字节，255 字节上限恰容 85 字；
 *  编号后缀半角计字节，超限时从 base 尾截保留编号与扩展名。纯逻辑无需 Robolectric。 */
class BmeBatch220CreateNameBoundaryTest {

    @Test fun singleNameBackslashAndFullwidth() {
        // 反斜杠拦截（手工复算：a 反斜杠 b 含分隔符判无效；斜杠既有口径不变）
        assertFalse(FileNameRules.isValidSingleName("a\\b"))
        assertFalse(FileNameRules.isValidSingleName("a/b"))
        // 纯全角空格归一为半角后 trim 为空判无效（原直判非空放行）；首尾全角不影响主体合法
        assertFalse(FileNameRules.isValidSingleName("\u3000"))
        assertFalse(FileNameRules.isValidSingleName("\u3000\u3000"))
        assertTrue(FileNameRules.isValidSingleName("a\u3000b.txt"))
        assertTrue(FileNameRules.isValidSingleName("\u3000a\u3000"))
        // 常规与既有保留名回归锁定
        assertFalse(FileNameRules.isValidSingleName("."))
        assertFalse(FileNameRules.isValidSingleName(".."))
        assertFalse(FileNameRules.isValidSingleName("...")) // 第314批尾点保留
        assertTrue(FileNameRules.isValidSingleName("a b.txt"))
    }

    @Test fun truncateByUtf8BytesNotChars() {
        // 三字节字 86 字 = 258 字节超限，截到 85 字恰 255 字节不切多字节字符
        val truncated = FileNameRules.truncateToMaxBytes("\u4e2d".repeat(86))
        assertEquals(85, truncated.length)
        assertEquals(255, FileNameRules.utf8ByteCount(truncated))
        // ab 后接中 100 字：2 + 84*3 = 254 字节，下一字将达 257 超限停，长度 2+84=86
        val mixed = FileNameRules.truncateToMaxBytes("ab" + "\u4e2d".repeat(100))
        assertEquals(86, mixed.length)
        assertEquals(254, FileNameRules.utf8ByteCount(mixed))
        // ASCII 260 字截 255 字与既有字符上限逐值一致；自定义上限 4 时 abc 后中字 3 字节将超停得 abc
        assertEquals(255, FileNameRules.truncateToMaxBytes("x".repeat(260)).length)
        assertEquals("abc", FileNameRules.truncateToMaxBytes("abc\u4e2ddef", 4))
    }

    @Test fun clipboardFullwidthFoldAndByteCap() {
        // 全角连续折为单个半角，纯全角归一空串
        assertEquals("a b", ClipboardPasteRules.toSingleLineName("a\u3000\u3000b"))
        assertEquals("", ClipboardPasteRules.toSingleLineName("\u3000\u3000"))
        assertFalse(ClipboardPasteRules.isUsableName("\u3000"))
        // 三字节 100 字按字节截 85 字（原按字符截 255 字达 765 字节超上限）；ASCII 260 字仍截 255 字
        assertEquals(85, ClipboardPasteRules.toSingleLineName("\u4e2d".repeat(100)).length)
        assertEquals(255, ClipboardPasteRules.toSingleLineName("x".repeat(260)).length)
        assertEquals(255, ClipboardPasteRules.MAX_PASTED_NAME_CHARS)
    }

    @Test fun vaultNumberedNameCappedAt255Bytes() {
        // 常规编号逐值不变（既有口径回归锁定）
        assertEquals("a (1).txt", VaultImportCheck.uniqueName("a.txt", setOf("a.txt")))
        assertEquals("README (1)", VaultImportCheck.uniqueName("README", setOf("README")))
        // a 写 251 + .txt 4 = 255 字节冲突，后缀半角 8 字节预算 247，截 base 至 247 字加后缀恰 255 字节
        val desiredA = "a".repeat(251) + ".txt"
        val cappedA = VaultImportCheck.uniqueName(desiredA, setOf(desiredA))
        assertEquals("a".repeat(247) + " (1).txt", cappedA)
        assertEquals(255, cappedA.toByteArray(Charsets.UTF_8).size)
        // 中 85 字 255 字节另加 .txt 冲突，后缀 8 字节预算 247，82 字 = 246 字节加后缀共 254 字节
        val desiredC = "\u4e2d".repeat(85) + ".txt"
        val cappedC = VaultImportCheck.uniqueName(desiredC, setOf(desiredC))
        assertEquals("\u4e2d".repeat(82) + " (1).txt", cappedC)
        assertEquals(254, cappedC.toByteArray(Charsets.UTF_8).size)
        // 无扩展名 b 255 字节冲突，后缀 (1) 前半角空格共 4 字节预算 251，截至 251 字恰 255 字节
        val desiredB = "b".repeat(255)
        val cappedB = VaultImportCheck.uniqueName(desiredB, setOf(desiredB))
        assertEquals("b".repeat(251) + " (1)", cappedB)
        assertEquals(255, cappedB.toByteArray(Charsets.UTF_8).size)
    }
}

