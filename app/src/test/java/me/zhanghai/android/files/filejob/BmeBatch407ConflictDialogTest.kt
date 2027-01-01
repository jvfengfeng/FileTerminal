package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch407ConflictDialogTest {
    @Test fun rowNameTruncatesKeepingExtension() {
        assertEquals("a.txt", ZipArchiveRules.conflictRowName407("a.txt"))
        assertEquals("", ZipArchiveRules.conflictRowName407(null))
        assertEquals("", ZipArchiveRules.conflictRowName407("   "))
        val longWithExt = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, longWithExt.length)
        val shown = ZipArchiveRules.conflictRowName407(longWithExt)
        assertEquals(28, shown.length)
        assertTrue(shown.endsWith(".jpg"))
        assertTrue(shown.startsWith("…"))
        // 无扩展长名截尾 28 字
        val noExt = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals(28, ZipArchiveRules.conflictRowName407(noExt).length)
    }
    @Test fun rowLabelJoinsRoleAndName() {
        assertEquals("原始文件 · a.txt", ZipArchiveRules.conflictRowLabel407("原始文件", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.conflictRowLabel407("", "a.txt"))
        assertEquals("a.txt", ZipArchiveRules.conflictRowLabel407(null, "a.txt"))
        assertEquals("原始文件", ZipArchiveRules.conflictRowLabel407("原始文件", ""))
        assertEquals("原始文件", ZipArchiveRules.conflictRowLabel407("原始文件", null))
        assertEquals("", ZipArchiveRules.conflictRowLabel407(null, null))
        // 标签修剪后拼（首尾空白不入行）
        assertEquals("替换为 · b.txt", ZipArchiveRules.conflictRowLabel407(" 替换为 ", " b.txt "))
        // 长名拼接后名段仍保扩展名、角色在行首可分辨源与目标
        val label = ZipArchiveRules.conflictRowLabel407("原始文件", "abcdefghijklmnopqrstuvwxyz0123456789.jpg")
        assertTrue(label.startsWith("原始文件 · …"))
        assertTrue(label.endsWith(".jpg"))
    }
    @Test fun role407AndParentRegression() {
        assertEquals("merge", ZipArchiveRules.conflictRole407(true))
        assertEquals("replace", ZipArchiveRules.conflictRole407(false))
        // 第391批回归：父目录名截断口径不变
        assertEquals("下载", ZipArchiveRules.conflictParentName391("下载"))
        assertEquals(28, ZipArchiveRules.conflictParentName391("abcdefghijklmnopqrstuvwxyz0123456789.jpg").length)
    }
}
