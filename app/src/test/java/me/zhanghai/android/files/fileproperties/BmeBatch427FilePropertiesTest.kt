package me.zhanghai.android.files.fileproperties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B427 property parent display, size line and label distinct. Hand computed.
class BmeBatch427FilePropertiesTest {

    @Test fun parentDisplayShortAndLong() {
        assertEquals("", FilePropertiesText.parentDisplay427(null))
        assertEquals("", FilePropertiesText.parentDisplay427(""))
        assertEquals("/sdcard/DCIM", FilePropertiesText.parentDisplay427(" /sdcard/DCIM "))
        val at56 = "a".repeat(56)
        assertEquals(at56, FilePropertiesText.parentDisplay427(at56))
        val at57 = "a".repeat(57)
        val out57 = FilePropertiesText.parentDisplay427(at57)
        assertEquals(56, out57.length)
        assertEquals("a".repeat(27) + "…" + "a".repeat(28), out57)
        val longPath = "/" + "dir/".repeat(20)
        val outLong = FilePropertiesText.parentDisplay427(longPath)
        assertEquals(56, outLong.length)
        assertTrue(outLong.startsWith("/dir/dir/dir/dir/dir/dir/d"))
        assertTrue(outLong.endsWith("dir/dir/"))
    }

    @Test fun sizeLineBranching() {
        assertEquals("1.0 KB", FilePropertiesText.sizeLine427(false, " 1.0 KB ", "ignored"))
        assertEquals("folder contents", FilePropertiesText.sizeLine427(true, "ignored", " folder contents "))
        assertEquals("", FilePropertiesText.sizeLine427(false, null, null))
        assertEquals("", FilePropertiesText.sizeLine427(true, "x", null))
    }

    @Test fun labelDistinctGates() {
        assertTrue(FilePropertiesText.labelDistinct427("大小", "1.0 KB"))
        assertFalse(FilePropertiesText.labelDistinct427("大小", "大小"))
        assertFalse(FilePropertiesText.labelDistinct427("", "x"))
        assertFalse(FilePropertiesText.labelDistinct427("类型", null))
        assertFalse(FilePropertiesText.labelDistinct427("路径", "路径 /tmp/x"))
    }

    @Test fun regression245And338() {
        assertTrue(FilePropertiesText.shouldOmitNameRow("a.txt", "a.txt"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("a.txt", "b.txt"))
        assertEquals(1, FilePropertiesText.displayLineCount338("x".repeat(10)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(100)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(200)))
        assertEquals("文本文件 (text/plain)", FilePropertiesText.typeLine("文本文件", "text/plain", "txt"))
    }
}
