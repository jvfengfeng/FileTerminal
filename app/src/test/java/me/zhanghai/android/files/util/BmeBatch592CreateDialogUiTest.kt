package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第592批：新建文件与文件夹对话框界面 UI 复查纯逻辑（手工核算）。
// 新增：nameDialogHelperText592——助手行显不可提交原因档位（空/冲突/未改名/控制字符/无效/过长），可提交回空串。
// 既有回归：529 确认门同源、405 分词、314 大小写、159 粘贴归一、93 字节上限、441 后缀。
class BmeBatch592CreateDialogUiTest {

    @Test fun helperText592Reasons() {
        assertEquals("名称不能为空", FileNameRules.nameDialogHelperText592(null))
        assertEquals("名称不能为空", FileNameRules.nameDialogHelperText592(""))
        assertEquals("名称不能为空", FileNameRules.nameDialogHelperText592("   "))
        assertEquals("已存在同名文件", FileNameRules.nameDialogHelperText592("x.txt", null, hasConflict = true))
        assertEquals("与原名相同", FileNameRules.nameDialogHelperText592("old.txt", "old.txt"))
        assertEquals("", FileNameRules.nameDialogHelperText592("NEW.txt", "old.txt"))
        assertEquals("名称包含不可见的控制字符", FileNameRules.nameDialogHelperText592("a\u0001b"))
        assertEquals("名称无效", FileNameRules.nameDialogHelperText592("a/b"))
        assertEquals("名称无效", FileNameRules.nameDialogHelperText592("a\\\\b"))
        assertEquals("名称无效", FileNameRules.nameDialogHelperText592("."))
        assertEquals("名称无效", FileNameRules.nameDialogHelperText592("a."))
        assertEquals("名称过长（最长 255 字节）", FileNameRules.nameDialogHelperText592("字".repeat(100)))
        assertEquals("", FileNameRules.nameDialogHelperText592("ok.txt"))
        assertEquals("", FileNameRules.nameDialogHelperText592("  ok.txt  "))
    }

    @Test fun regression529GateConsistent() {
        // 助手行非空档位与 529 确认门不可提交同源（可提交则助手回空串）
        assertFalse(FileNameRules.nameDialogCanSubmit529(""))
        assertFalse(FileNameRules.nameDialogCanSubmit529("a/b"))
        assertFalse(FileNameRules.nameDialogCanSubmit529("old.txt", "old.txt"))
        assertTrue(FileNameRules.nameDialogCanSubmit529("ok.txt"))
        assertEquals("", FileNameRules.nameDialogHelperText592("ok.txt"))
        // 冲突档先于未改名判定（与 helper592 顺序一致：冲突文案优先）
        assertEquals("已存在同名文件", FileNameRules.nameDialogHelperText592("old.txt", "old.txt", hasConflict = true))
    }

    @Test fun regression405_314_159_93() {
        assertEquals(FileNameRules.NameProblem405.EMPTY, FileNameRules.problem405(""))
        assertEquals(FileNameRules.NameProblem405.CONTROL_CHAR, FileNameRules.problem405("a\u0001b"))
        assertEquals(FileNameRules.NameProblem405.SEPARATOR_OR_RESERVED, FileNameRules.problem405("a/b"))
        assertTrue(FileNameRules.isOnlyCaseChange("a.txt", "A.TXT"))
        assertEquals("a b", ClipboardPasteRules.toSingleLineName("a\u3000b"))
        assertEquals(255, FileNameRules.utf8ByteCount(ClipboardPasteRules.toSingleLineName("字".repeat(100))))
        assertEquals(".tar.gz", FileNameRules.nameExtensionSuffix441("archive.tar.gz"))
    }
}
