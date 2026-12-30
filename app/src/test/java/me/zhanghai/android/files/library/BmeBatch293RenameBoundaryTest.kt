package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch293RenameBoundaryTest {

    @Test fun tooLongNewNameBlocked() {
        // 手工核算：255 ASCII 字节内放行，256 字节判过长；三字节字符 86 个为 258 字节判过长，85 个为 255 字节放行
        assertTrue(BatchRename.isWithinMaxBytes("a".repeat(255)))
        assertFalse(BatchRename.isWithinMaxBytes("a".repeat(256)))
        assertFalse(BatchRename.isWithinMaxBytes("中".repeat(86)))
        assertTrue(BatchRename.isWithinMaxBytes("中".repeat(85)))
        val rule = BatchRename.Rule(mode = BatchRename.Mode.AFFIX, prefix = "p".repeat(250))
        val plan = BatchRename.buildPlan(listOf("abcdef.txt"), listOf("/d"), mapOf("/d" to setOf("abcdef.txt")), rule)
        assertEquals(BatchRename.Issue.TOO_LONG, plan[0].issue)
        assertEquals("新名过长", BatchRename.issueText(BatchRename.Issue.TOO_LONG))
        assertTrue(BatchRename.hasBlockingConflict(plan))
    }

    @Test fun trailingDotExtensionAligned() {
        // 手工核算：末尾点不作扩展名（a. 基名为 a.、扩展为空）；正常 .txt 与隐藏名 .gitignore 口径不变
        assertEquals("", BatchRename.extensionOf("a."))
        assertEquals("a.", BatchRename.baseOf("a."))
        assertEquals(".txt", BatchRename.extensionOf("a.txt"))
        assertEquals("a", BatchRename.baseOf("a.txt"))
        assertEquals("", BatchRename.extensionOf(".hidden"))
        assertEquals(".hidden", BatchRename.baseOf(".hidden"))
        // 后缀模式对尾点名不再拆空扩展拼游离点：前后缀直接拼到整名后
        assertEquals("xa.y", BatchRename.generate("a.", BatchRename.Rule(mode = BatchRename.Mode.AFFIX, prefix = "x", suffix = "y"), 0))
    }

    @Test fun validAndDuplicateUnchanged() {
        // 既有口径回归：合法判定与批内重复阻断、序号补零不变
        assertTrue(BatchRename.isValidName("ok.txt"))
        assertFalse(BatchRename.isValidName("a/b.txt"))
        assertEquals("f01.txt", BatchRename.generate("a.txt", BatchRename.Rule(mode = BatchRename.Mode.SEQUENCE, baseName = "f", startIndex = 1, digits = 2), 0))
        val dupPlan = BatchRename.buildPlan(listOf("a.txt", "a.txt"), listOf("/d", "/d"), mapOf("/d" to setOf("a.txt")), BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "z"))
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, dupPlan[0].issue)
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, dupPlan[1].issue)
    }
}
