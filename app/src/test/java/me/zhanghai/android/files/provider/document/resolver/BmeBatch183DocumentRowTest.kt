package me.zhanghai.android.files.provider.document.resolver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第183批：远程与文档提供方边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch183DocumentRowTest {

    @Test fun usableChildRowRules() {
        // 文档 id 与显示名都非空才可用，任一缺失跳行
        assertTrue(DocumentRowRules.isUsableChildRow("doc1", "a.txt"))
        assertFalse(DocumentRowRules.isUsableChildRow(null, "a.txt"))
        assertFalse(DocumentRowRules.isUsableChildRow("doc1", null))
        assertFalse(DocumentRowRules.isUsableChildRow("", "a.txt"))
        assertFalse(DocumentRowRules.isUsableChildRow("doc1", ""))
        assertFalse(DocumentRowRules.isUsableChildRow(null, null))
    }

    @Test fun sizeNormalizeAndProgressTotal() {
        // 未知负数归一 -1，零保留，正数原样；进度分母正数原样、其余归零
        assertEquals(-1L, DocumentRowRules.normalizeSize(null))
        assertEquals(-1L, DocumentRowRules.normalizeSize(-1L))
        assertEquals(-1L, DocumentRowRules.normalizeSize(-4096L))
        assertEquals(0L, DocumentRowRules.normalizeSize(0L))
        assertEquals(12345L, DocumentRowRules.normalizeSize(12345L))
        assertEquals(12345L, DocumentRowRules.progressTotal(12345L))
        assertEquals(0L, DocumentRowRules.progressTotal(0L))
        assertEquals(0L, DocumentRowRules.progressTotal(-1L))
    }

    @Test fun percentEncodingDecodableRules() {
        // 合法百分号编码与普通 ASCII 可解；不完整、非十六进制、非 ASCII 不可解
        assertTrue(DocumentRowRules.isDecodablePercentEncoding("/plain/path.txt"))
        assertTrue(DocumentRowRules.isDecodablePercentEncoding("%E4%B8%AD%E6%96%87.txt"))
        assertTrue(DocumentRowRules.isDecodablePercentEncoding("a%20b"))
        assertFalse(DocumentRowRules.isDecodablePercentEncoding("a%2"))
        assertFalse(DocumentRowRules.isDecodablePercentEncoding("a%zz"))
        assertFalse(DocumentRowRules.isDecodablePercentEncoding("a%"))
        assertFalse(DocumentRowRules.isDecodablePercentEncoding("a中b"))
    }
}
