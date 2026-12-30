package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第309批：手工复算打开上限数值、保险箱预览同口径解码与采样及旋转映射逐值不变
class BmeBatch309ViewerBoundaryTest {

    @Test fun openAndSaveLimitSameValue() {
        // 手工核算：打开与保存同为 1MiB=1048576；旧写法的 1024 乘以 1048576 为 1073741824（1GiB）
        assertEquals(1048576L, TextEncodingRules.MAX_SAVE_BYTES)
        assertEquals(1073741824L, 1024L * 1048576L)
        assertFalse(TextEncodingRules.exceedsSaveLimit(1048576L))
        assertTrue(TextEncodingRules.exceedsSaveLimit(1048577L))
        assertEquals("文件过大（2097152 字节），超过编辑上限 1048576 字节，无法打开编辑", TextEncodingRules.tooLargeMessage(2097152L, 1048576L))
    }

    @Test fun vaultPreviewDecodesViaSharedRules() {
        // 手工核算：无 BOM 纯 ASCII UTF-16LE 应识别 UTF-16LE 并解出原文而非满屏 NUL
        val utf16le = byteArrayOf(0x61, 0x00, 0x62, 0x00, 0x63, 0x00, 0x64, 0x00)
        assertEquals("UTF-16LE", TextEncodingRules.detectCharsetName(utf16le))
        assertEquals("abcd", TextEncodingRules.decodeBytes(utf16le, TextEncodingRules.detectCharsetName(utf16le)))
        // UTF-8 BOM 剥离后文本不留不可见 BOM 字符
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 0x68, 0x69)
        assertEquals("hi", TextEncodingRules.decodeBytes(bom, TextEncodingRules.detectCharsetName(bom)))
        // GBK 你好四字节仍回 GBK，旧严格 UTF-8 失败回退 GBK 口径不变
        val gbk = byteArrayOf(0xC4.toByte(), 0xE3.toByte(), 0xBA.toByte(), 0xC3.toByte())
        assertEquals("GBK", TextEncodingRules.detectCharsetName(gbk))
        assertEquals("你好", TextEncodingRules.decodeBytes(gbk, TextEncodingRules.detectCharsetName(gbk)))
    }

    @Test fun exifAndSampleMappingUnchanged() {
        // 手工核算：第95与223批映射逐值不变，仅对账
        assertEquals(90, me.zhanghai.android.files.reader.ImageDecodeRules.exifRotationDegrees(6))
        assertEquals(180, me.zhanghai.android.files.reader.ImageDecodeRules.exifRotationDegrees(3))
        assertEquals(270, me.zhanghai.android.files.reader.ImageDecodeRules.exifRotationDegrees(8))
        assertEquals(0, me.zhanghai.android.files.reader.ImageDecodeRules.exifRotationDegrees(1))
        assertTrue(me.zhanghai.android.files.reader.ImageDecodeRules.exifNeedsHorizontalFlip(2))
        assertEquals(4, me.zhanghai.android.files.reader.ImageDecodeRules.sampleSize(8192, 100, 2048))
    }
}
