package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第400批 文件详情权限与哈希信息 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch400HashDetailUiTest {

    @Test fun titleLineTrims() {
        assertEquals("a.txt", FileHash.titleLine400("a.txt"))
        assertEquals(5, FileHash.titleLine400("a.txt").length)
        assertEquals("a.txt", FileHash.titleLine400("  a.txt  "))
        assertEquals("", FileHash.titleLine400("   "))
    }

    @Test fun resultLineWithoutFileName() {
        // 1024 字节为 1.0 KB；64 位全 a 截为首16加省略加尾16共33字；结果行不含文件名（首行已承载）
        val hex64 = "a".repeat(64)
        val line = FileHash.resultLine400(hex64, 1024L)
        assertEquals("SHA-256（1.0 KB）：\n" + "a".repeat(16) + "\u2026" + "a".repeat(16), line)
        assertEquals(50, line.length)
        assertFalse(line.contains("a.txt"))
        // 空摘要档：只回头行共14字（SHA-256（0 B）： 8字加换行1，再加空串为9？逐字数下注释改正）
        val empty = FileHash.resultLine400(null, 0L)
        assertEquals("SHA-256（0 B）：\n", empty)
        assertEquals(14, empty.length)
    }

    @Test fun dedupHelpersRegression() {
        // 第245批名称行去重回归；第338批详情行数回归（56字内1行、57字2行、121字3行）
        assertTrue(me.zhanghai.android.files.fileproperties.FilePropertiesText.shouldOmitNameRow("a.txt", "a.txt"))
        assertEquals(1, me.zhanghai.android.files.fileproperties.FilePropertiesText.displayLineCount338("x".repeat(56)))
        assertEquals(2, me.zhanghai.android.files.fileproperties.FilePropertiesText.displayLineCount338("x".repeat(57)))
        assertEquals(3, me.zhanghai.android.files.fileproperties.FilePropertiesText.displayLineCount338("x".repeat(121)))
    }

    @Test fun copyHexRegression() {
        // 复制永远完整串（trim），展示截断不影响复制口径（第291批）
        val hex64 = "b".repeat(64)
        assertEquals(hex64, FileHash.copyHex("  " + hex64 + "  "))
        assertEquals(64, FileHash.copyHex(hex64).length)
        assertEquals(33, FileHash.displayHex(hex64).length)
    }
}
