package me.zhanghai.android.files.fileproperties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第535批：文件属性详情弹窗 UI 复查纯逻辑（手工核算）。
// 1) valueRowContentDescription535：截断行读屏回标签加完整原值，视觉427/449截断不变。
// 2) fullValueForCopy535：读屏/复制回整值（trim），空回空串。
// 既有口径回归：427中段截断56字、449可点击读屏、338行数分档、245名称行去重、507媒体标题去重。
class BmeBatch535FilePropertiesDetailUiTest {

    @Test fun valueRowDescription() {
        // 手工核算：标签：完整值（各自 trim），单侧空只回另一侧，双空回空串
        assertEquals("上级目录：/sdcard/DCIM", FilePropertiesText.valueRowContentDescription535("上级目录", "/sdcard/DCIM"))
        assertEquals("上级目录：/sdcard/DCIM", FilePropertiesText.valueRowContentDescription535(" 上级目录 ", "  /sdcard/DCIM  "))
        assertEquals("/sdcard/DCIM", FilePropertiesText.valueRowContentDescription535("", "/sdcard/DCIM"))
        assertEquals("/sdcard/DCIM", FilePropertiesText.valueRowContentDescription535(null, "/sdcard/DCIM"))
        assertEquals("上级目录", FilePropertiesText.valueRowContentDescription535("上级目录", ""))
        assertEquals("", FilePropertiesText.valueRowContentDescription535(null, null))
        assertEquals("", FilePropertiesText.valueRowContentDescription535("  ", "  "))
        // 长路径：视觉经427截为56字（27+省略+28），读屏回完整原路径不截断
        val longPath = "/" + "dir/".repeat(20)
        val shown535 = FilePropertiesText.parentDisplay427(longPath)
        assertEquals(56, shown535.length)
        assertEquals("上级目录：" + longPath, FilePropertiesText.valueRowContentDescription535("上级目录", longPath))
    }

    @Test fun fullValueCopy() {
        assertEquals("/sdcard/DCIM", FilePropertiesText.fullValueForCopy535("  /sdcard/DCIM  "))
        assertEquals("", FilePropertiesText.fullValueForCopy535(null))
        assertEquals("", FilePropertiesText.fullValueForCopy535("   "))
        val longVal = "x".repeat(200)
        assertEquals(longVal, FilePropertiesText.fullValueForCopy535(longVal))
    }

    @Test fun regression427_449_338_245_507() {
        // 427：57字中段截断27+省略+28=56字逐值不变
        val out57 = FilePropertiesText.parentDisplay427("a".repeat(57))
        assertEquals(56, out57.length)
        assertEquals("a".repeat(27) + "…" + "a".repeat(28), out57)
        // 449：可点击行读屏逐值不变
        assertEquals("所有者，可点击修改", FilePropertiesText.clickableRowDesc449("所有者", true))
        assertEquals("", FilePropertiesText.clickableRowDesc449("所有者", false))
        // 338：行数分档56/120逐值不变
        assertEquals(1, FilePropertiesText.displayLineCount338("x".repeat(10)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(100)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(200)))
        // 245：短名标题同名省名称行逐值不变
        assertTrue(FilePropertiesText.shouldOmitNameRow("a.txt", "a.txt"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("a.txt", "b.txt"))
        // 507：媒体标题同名（含去扩展）整行省略逐值不变
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("song.mp3", "song.mp3"))
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("song", "song.mp3"))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", "song.mp3"))
    }
}
