package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch225TextEditBoundaryTest {

    @Test fun canonicalNameNormalizesAliases() {
        assertEquals("UTF-8", TextEncodingRules.canonicalCharsetName("UTF-8"))
        assertEquals("UTF-8", TextEncodingRules.canonicalCharsetName("UTF8"))
        assertEquals("GBK", TextEncodingRules.canonicalCharsetName("GBK"))
        assertEquals("UTF-8", TextEncodingRules.canonicalCharsetName("no-such-charset-xyz"))
        assertEquals("UTF-8", TextEncodingRules.canonicalCharsetName(""))
        assertEquals("UTF-16LE", TextEncodingRules.canonicalCharsetName("UTF-16LE"))
    }

    @Test fun tooLargeMessageHasValues() {
        val msg = TextEncodingRules.tooLargeMessage(2097152L, 1048576L)
        assertTrue(msg.contains("2097152"))
        assertTrue(msg.contains("1048576"))
        assertEquals("文件过大（2097152 字节），超过编辑上限 1048576 字节，无法打开编辑", msg)
    }
}
