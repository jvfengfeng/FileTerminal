package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch151TextEncodingTest {

    @Test fun detectCharsetName() {
        // BOM 三型：UTF-8 BOM、UTF-16LE BOM、UTF-16BE BOM
        assertEquals("UTF-8", TextEncodingRules.detectCharsetName(
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 0x61)))
        assertEquals("UTF-16LE", TextEncodingRules.detectCharsetName(
            byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x61, 0x00)))
        assertEquals("UTF-16BE", TextEncodingRules.detectCharsetName(
            byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0x00, 0x61)))
        // 纯 ASCII 严格 UTF-8 -> UTF-8；空字节 -> UTF-8（严格通过）
        assertEquals("UTF-8", TextEncodingRules.detectCharsetName("hello".toByteArray()))
        assertEquals("UTF-8", TextEncodingRules.detectCharsetName(byteArrayOf()))
        // 无 BOM 纯 ASCII UTF-16LE（61 00 62 00 63 00 64 00，每对高字节零、低字节非零）-> 一级拦截 UTF-16LE
        assertEquals("UTF-16LE", TextEncodingRules.detectCharsetName(
            byteArrayOf(0x61, 0x00, 0x62, 0x00, 0x63, 0x00, 0x64, 0x00)))
        assertEquals("UTF-16BE", TextEncodingRules.detectCharsetName(
            byteArrayOf(0x00, 0x61, 0x00, 0x62, 0x00, 0x63, 0x00, 0x64)))
        // GBK 你好（C4 E3 BA C3）：非严格 UTF-8、非 ASCII-UTF16 零分布、奇数长度 4 时
        // 二级 UTF-16 样本不足长度门（小于 16）不命中 -> 回退 GBK
        val gbk = byteArrayOf(0xC4.toByte(), 0xE3.toByte(), 0xBA.toByte(), 0xC3.toByte())
        assertEquals("GBK", TextEncodingRules.detectCharsetName(gbk))
        // charsetOrDefault：合法名原样，未知/空名回退 UTF-8
        assertEquals("GBK", TextEncodingRules.charsetOrDefault("GBK").name())
        assertEquals("UTF-8", TextEncodingRules.charsetOrDefault("no-such-charset-xyz").name())
        assertEquals("UTF-8", TextEncodingRules.charsetOrDefault("").name())
        assertTrue(TextEncodingRules.charsetOrDefault("UTF-16LE") == charset("UTF-16LE"))
    }

    @Test fun decodeBytesStripsBom() {
        // UTF-8 BOM 以 UTF-8 解码剥 BOM
        assertEquals("hi", TextEncodingRules.decodeBytes(
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 0x68, 0x69), "UTF-8"))
        // 无 BOM 的 UTF-8 内容不变
        assertEquals("hi", TextEncodingRules.decodeBytes(
            byteArrayOf(0x68, 0x69), "UTF-8"))
        // UTF-16LE BOM 以 UTF-16LE 解码剥 BOM：FF FE 61 00 -> a
        assertEquals("a", TextEncodingRules.decodeBytes(
            byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x61, 0x00), "UTF-16LE"))
        // GBK 内容以 GBK 解码还原同一文本（打开按 GBK 保存按 GBK，不改编码）
        val gbk = byteArrayOf(0xC4.toByte(), 0xE3.toByte(), 0xBA.toByte(), 0xC3.toByte())
        assertEquals("你好", TextEncodingRules.decodeBytes(gbk, "GBK"))
        // 编码名大小写：菜单项名为 Charset.name（如 UTF-16LE），同一口径
        assertEquals("a", TextEncodingRules.decodeBytes(
            byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x61, 0x00), "UTF-16LE"))
        // 未知编码名走回退的 UTF-8 解码（内容为纯 ASCII 时可读）
        assertEquals("hi", TextEncodingRules.decodeBytes(byteArrayOf(0x68, 0x69), "bad-name-xyz"))
    }
}
