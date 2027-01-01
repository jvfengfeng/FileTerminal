package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch405NameDialogTest {
    @Test fun problemClassification() {
        assertEquals(FileNameRules.NameProblem405.EMPTY, FileNameRules.problem405(""))
        assertEquals(FileNameRules.NameProblem405.EMPTY, FileNameRules.problem405("   "))
        // 控制字符优先于分隔符判定（内嵌 tab 代码 9 小于 0x20）
        val ctrl = "a" + 9.toChar() + "b"
        assertEquals(FileNameRules.NameProblem405.CONTROL_CHAR, FileNameRules.problem405(ctrl))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("a/b"))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("a."))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("."))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405(".."))
        // 256 个 ASCII 字母 = 256 字节超 255；255 字正好不超
        val long256 = "a".repeat(256)
        assertEquals(256, FileNameRules.utf8ByteCount(long256))
        assertEquals(FileNameRules.NameProblem405.TOO_LONG, FileNameRules.problem405(long256))
        assertNull(FileNameRules.problem405("a".repeat(255)))
        assertNull(FileNameRules.problem405("ok.txt"))
        assertNull(FileNameRules.problem405("folder"))
    }
    @Test fun vaultErrorText() {
        assertEquals("名称不能为空", FileNameRules.vaultNameError405(""))
        assertEquals("名称包含不可见的控制字符", FileNameRules.vaultNameError405("a" + 1.toChar() + "b"))
        assertEquals("名称无效：不能包含斜杠或以点号结尾", FileNameRules.vaultNameError405("a/b"))
        assertEquals("名称无效：不能包含斜杠或以点号结尾", FileNameRules.vaultNameError405("a."))
        assertEquals("名称过长（最长 255 字节）", FileNameRules.vaultNameError405("a".repeat(256)))
        assertNull(FileNameRules.vaultNameError405("ok.txt"))
    }
    @Test fun archiveSuffix() {
        assertEquals(".zip", FileNameRules.archiveSuffix405("zip"))
        assertEquals(".tar.xz", FileNameRules.archiveSuffix405("tar.xz"))
        assertEquals(".7z", FileNameRules.archiveSuffix405(".7z"))
        assertEquals("", FileNameRules.archiveSuffix405(""))
        assertEquals("", FileNameRules.archiveSuffix405(" . "))
        // 空主名拼接保持空串（空名拦截仍生效）；非空按既有口径末尾追加
        assertEquals("", FileNameRules.withArchiveSuffix405("", "zip"))
        assertEquals("pack.zip", FileNameRules.withArchiveSuffix405("pack", "zip"))
        assertEquals("pack.tar.xz", FileNameRules.withArchiveSuffix405("pack", "tar.xz"))
        assertTrue(FileNameRules.withArchiveSuffix405("pack", "zip").endsWith(".zip"))
    }
}
