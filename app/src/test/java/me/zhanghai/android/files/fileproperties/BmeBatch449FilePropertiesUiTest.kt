package me.zhanghai.android.files.fileproperties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch449FilePropertiesUiTest {
    @Test fun middleTruncate() {
        assertEquals("", FilePropertiesText.middleTruncate449(null, 56))
        assertEquals("", FilePropertiesText.middleTruncate449("  ", 56))
        assertEquals("/sdcard", FilePropertiesText.middleTruncate449(" /sdcard ", 56))
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", FilePropertiesText.middleTruncate449("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", 56))
        val out449 = FilePropertiesText.middleTruncate449("/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", 56)
        assertEquals(56, out449.length)
        assertEquals("/aaaaaaaaaaaaaaaaaaaaaaaaaa…aaaaaaaaaaaaaaaaaaaaaaaaaaaa", out449)
        assertEquals(8, FilePropertiesText.middleTruncate449("123456789", 2).length)
    }
    @Test fun clickableDesc() {
        assertEquals("所有者，可点击修改", FilePropertiesText.clickableRowDesc449("所有者", true))
        assertEquals("", FilePropertiesText.clickableRowDesc449("所有者", false))
        assertEquals("", FilePropertiesText.clickableRowDesc449(null, true))
        assertEquals("", FilePropertiesText.clickableRowDesc449("  ", true))
    }
    @Test fun regressions() {
        assertEquals(56, FilePropertiesText.parentDisplay427("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").length)
        assertEquals(1, FilePropertiesText.displayLineCount338("xxxxxxxxxx"))
        assertTrue(FilePropertiesText.labelDistinct427("大小", "1.0 KB"))
    }
}

