package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch93FileNameTest {

    @Test fun utf8ByteCount() {
        // 手工核算：UTF-8 字节数 a=1，汉字 3 字节，emoji(U+1F600) 4 字节。
        assertEquals(0, FileNameRules.utf8ByteCount(""))
        assertEquals(3, FileNameRules.utf8ByteCount("abc"))
        assertEquals(3, FileNameRules.utf8ByteCount("\u4e2d")) // 中=3字节
        assertEquals(8, FileNameRules.utf8ByteCount("a\u4e2d\u6587b")) // a(1)+中(3)+文(3)+b(1)=8
        assertEquals(4, FileNameRules.utf8ByteCount("\uD83D\uDE00")) // emoji 1个字符 4字节
        // 255 个 'a' = 255 字节；256 个 'a' = 256 字节
        assertEquals(255, FileNameRules.utf8ByteCount("a".repeat(255)))
        assertEquals(256, FileNameRules.utf8ByteCount("a".repeat(256)))
        // 85 个汉字 *3 = 255 字节；86 个 = 258 字节
        assertEquals(255, FileNameRules.utf8ByteCount("\u4e2d".repeat(85)))
        assertEquals(258, FileNameRules.utf8ByteCount("\u4e2d".repeat(86)))
        // 典型： "file.txt" = 8 字节
        assertEquals(8, FileNameRules.utf8ByteCount("file.txt"))
    }

    @Test fun bounds() {
        assertFalse(FileNameRules.isWithinMaxBytes(""))
        assertTrue(FileNameRules.isWithinMaxBytes("a".repeat(255)))
        assertFalse(FileNameRules.isWithinMaxBytes("a".repeat(256)))
        assertTrue(FileNameRules.isWithinMaxBytes("\u4e2d".repeat(85)))
        assertFalse(FileNameRules.isWithinMaxBytes("\u4e2d".repeat(86)))
        assertFalse(FileNameRules.isTooLong("abc"))
        assertFalse(FileNameRules.isTooLong("a".repeat(255)))
        assertTrue(FileNameRules.isTooLong("a".repeat(256)))
        assertTrue(FileNameRules.isTooLong("\u4e2d".repeat(86)))
        // 空格/中文/emoji 短名均合法（不因字符种类误判）
        assertTrue(FileNameRules.isWithinMaxBytes("my file \u4e2d\u6587.txt"))
        assertFalse(FileNameRules.isTooLong("my file \u4e2d\u6587.txt"))
    }
}
