package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch81VaultRowTest {

    @Test fun baseLineFoldersAndFiles() {
        assertEquals("文件夹 · 3 项", VaultRowInfo.baseLine(true, 3, "0 B", "2026-01-01"))
        assertEquals("文件夹 · 0 项", VaultRowInfo.baseLine(true, -2, "0 B", "2026-01-01"))
        assertEquals("1.00 MB · 2026-01-01 10:00", VaultRowInfo.baseLine(false, 0, "1.00 MB", "2026-01-01 10:00"))
        assertEquals("1.00 MB", VaultRowInfo.baseLine(false, 0, " 1.00 MB ", ""))
        assertEquals("2026-01-01", VaultRowInfo.baseLine(false, 0, "", "2026-01-01"))
        assertEquals("", VaultRowInfo.baseLine(false, 0, "", ""))
    }

    @Test fun secondaryLinePriority() {
        // 有标签有备注：只显示标签（不再两行堆叠）；标签文本以空格拼接
        assertEquals("#a #b", VaultRowInfo.secondaryLine(listOf("a", "b"), "备注内容"))
        assertEquals("#a", VaultRowInfo.secondaryLine(listOf("a"), ""))
        // 无标签有备注：显示备注
        assertEquals("备注内容", VaultRowInfo.secondaryLine(emptyList(), " 备注内容 "))
        assertEquals("", VaultRowInfo.secondaryLine(emptyList(), ""))
        assertEquals("", VaultRowInfo.tagsText(emptyList()))
        assertEquals("#x #y", VaultRowInfo.tagsText(listOf("x", "y")))
    }

    @Test fun hasSecondaryAndResident() {
        assertTrue(VaultRowInfo.hasSecondaryLine(listOf("a"), ""))
        assertTrue(VaultRowInfo.hasSecondaryLine(emptyList(), "备注"))
        assertFalse(VaultRowInfo.hasSecondaryLine(emptyList(), ""))
        assertFalse(VaultRowInfo.hasSecondaryLine(emptyList(), "  "))
        assertEquals(listOf("移动到…"), VaultRowInfo.selectionResidentLabels())
        assertEquals("0", VaultRowInfo.formatCount(0))
        assertEquals("12", VaultRowInfo.formatCount(12))
        assertEquals("0", VaultRowInfo.formatCount(-3))
    }
}