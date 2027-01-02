package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第529批：文件重命名与新建文件弹窗 UI 复查纯逻辑（手工核算）。
// 1) nameDialogCanSubmit529：与对话框既有校验同源（problem405 分词 + 冲突回调 + 未改名判定）。
// 2) originalNameLine529：重命名原文件名整行明示（仅 trim，完整原名由视图单行省略、读屏完整）。
// 既有口径回归：405 分词与后缀拼接、409 已知后缀剥离、441 重命名后缀与归档有效后缀、
// 314 大小写放行、159 粘贴归一截断、93 字节上限。
class BmeBatch529RenameCreateDialogUiTest {

    @Test fun nameDialogCanSubmitGate() {
        // 合法且无冲突真（新建 initialName=null 与改名新名同判）
        assertTrue(FileNameRules.nameDialogCanSubmit529("notes.txt"))
        assertTrue(FileNameRules.nameDialogCanSubmit529("notes.txt", "old.txt"))
        assertTrue(FileNameRules.nameDialogCanSubmit529("NEW.txt", "old.txt"))
        // 冲突回调真即恒假（复刻 hasFileWithNameExcluding 结论）
        assertFalse(FileNameRules.nameDialogCanSubmit529("notes.txt", null, hasConflict = true))
        assertFalse(FileNameRules.nameDialogCanSubmit529("notes.txt", "old.txt", hasConflict = true))
        // 空/空白/非法分词恒假（与 problem405 同判）
        assertFalse(FileNameRules.nameDialogCanSubmit529(""))
        assertFalse(FileNameRules.nameDialogCanSubmit529(null))
        assertFalse(FileNameRules.nameDialogCanSubmit529("   "))
        assertFalse(FileNameRules.nameDialogCanSubmit529("a/b"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("a\\b"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("."))
        assertFalse(FileNameRules.nameDialogCanSubmit529(".."))
        assertFalse(FileNameRules.nameDialogCanSubmit529("a."))
        assertFalse(FileNameRules.nameDialogCanSubmit529("a\u0001b"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("字".repeat(100))) // 300 字节超限
    }

    @Test fun unchangedNameGate() {
        // 未改名恒假（含归一等价：全角空格与首尾空白、159 归一口径）
        assertFalse(FileNameRules.nameDialogCanSubmit529("old.txt", "old.txt"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("  old.txt  ", "old.txt"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("old\u3000.txt", "old .txt"))

        // 仅大小写变化不等于未改名（314 放行口径：冲突由回调排除自身后定，本门不拦截）
        assertTrue(FileNameRules.isOnlyCaseChange("a.txt", "A.TXT"))
        assertTrue(FileNameRules.nameDialogCanSubmit529("A.TXT", "a.txt"))
    }

    @Test fun originalNameLineText() {
        assertEquals("photo.jpg", FileNameRules.originalNameLine529("photo.jpg"))
        assertEquals("photo.jpg", FileNameRules.originalNameLine529("  photo.jpg  "))
        assertEquals("归档.tar.gz", FileNameRules.originalNameLine529("归档.tar.gz"))
        assertEquals("", FileNameRules.originalNameLine529(null))
        assertEquals("", FileNameRules.originalNameLine529("   "))
        assertEquals("", FileNameRules.originalNameLine529(""))
    }

    @Test fun regression405_409_441_314_159() {
        // 405 分词逐值不变
        assertEquals(FileNameRules.NameProblem405.EMPTY, FileNameRules.problem405(""))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("a/b"))
        assertEquals(FileNameRules.NameProblem405.TOO_LONG, FileNameRules.problem405("字".repeat(100)))
        assertEquals(null, FileNameRules.problem405("ok.txt"))
        // 441 重命名后缀（双后缀同源）与归档有效后缀不变
        assertEquals(".tar.gz", FileNameRules.nameExtensionSuffix441("archive.tar.gz"))
        assertEquals("", FileNameRules.nameExtensionSuffix441("noext"))
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack", "zip"))
        assertEquals(".zip", FileNameRules.effectiveArchiveSuffix441("pack.zip", "zip"))
        // 409 已知后缀剥离不变
        assertEquals("pack", FileNameRules.stripKnownArchiveSuffix409("pack.zip"))
        assertEquals("pack.jpg", FileNameRules.stripKnownArchiveSuffix409("pack.jpg"))
        // 159 粘贴归一（全角空格折半角、首尾折叠、多行折空格）与 93 字节上限不变
        assertEquals("a b", ClipboardPasteRules.toSingleLineName("a\u3000b"))
        assertEquals("a b", ClipboardPasteRules.toSingleLineName("a\nb"))
        assertEquals(255, FileNameRules.utf8ByteCount(ClipboardPasteRules.toSingleLineName("字".repeat(100))))
        assertTrue(FileNameRules.isWithinMaxBytes("ok.txt"))
        assertTrue(FileNameRules.isTooLong("字".repeat(100)))
    }
}
