package me.zhanghai.android.files.fileproperties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第582批：文件属性详情次级页 UI 复查纯逻辑（手工核算）。
// 1) longValueRowContentDescription582：普通长行（>56）回标签加完整值，短值回空串保持既有朗读。
// 2) addressRowContentDescription582：地址回填读屏（有值回完整值、空回未知、标签或值单侧空同 535）。
// 3) mediaTitleDisplay582：长媒体标题中截保头尾共 56 字，短标题原样，空回空串。
// 既有回归：535 读屏整值、449 中截与可点描述、338 行数分档、507 媒体标题去重、427 父目录中截、245 名称行去重。
class BmeBatch582FilePropertiesDetailUiTest {

    @Test fun longValueRowDescription582() {
        // 短值（含恰界 56 与空）回空串：读屏仍走框内文本
        assertEquals("", FilePropertiesText.longValueRowContentDescription582("软件", "a".repeat(56)))
        assertEquals("", FilePropertiesText.longValueRowContentDescription582("软件", ""))
        assertEquals("", FilePropertiesText.longValueRowContentDescription582("软件", null))
        assertEquals("", FilePropertiesText.longValueRowContentDescription582("软件", "   "))
        // 57 字超界回标签加整值，与 535 同句式
        val v57 = "a".repeat(57)
        assertEquals("软件：" + v57, FilePropertiesText.longValueRowContentDescription582("软件", v57))
        // 长值 trim 后判定：含首尾空白真实长 57 超界（trim 后 57）
        assertEquals("软件：" + v57, FilePropertiesText.longValueRowContentDescription582(" 软件 ", "  " + v57 + " "))
        // 标签空回纯值（535 同口径）
        assertEquals(v57, FilePropertiesText.longValueRowContentDescription582("", v57))
        assertEquals(v57, FilePropertiesText.longValueRowContentDescription582(null, v57))
    }

    @Test fun addressRowDescription582() {
        assertEquals("地址：北京市朝阳区", FilePropertiesText.addressRowContentDescription582("地址", "北京市朝阳区", "未知"))
        assertEquals("地址：未知", FilePropertiesText.addressRowContentDescription582("地址", null, "未知"))
        assertEquals("地址：未知", FilePropertiesText.addressRowContentDescription582("地址", "   ", "未知"))
        assertEquals("地址：未知", FilePropertiesText.addressRowContentDescription582("地址", "", "未知"))
        // 标签空回值侧（535 valueRowContentDescription535 单侧空口径）
        assertEquals("未知", FilePropertiesText.addressRowContentDescription582("", null, "未知"))
        assertEquals("北京市朝阳区", FilePropertiesText.addressRowContentDescription582(null, " 北京市朝阳区 ", "未知"))
    }

    @Test fun mediaTitleDisplay582() {
        // 短标题原样（trim 后）
        assertEquals("夜曲", FilePropertiesText.mediaTitleDisplay582("夜曲"))
        assertEquals("夜曲", FilePropertiesText.mediaTitleDisplay582("  夜曲  "))
        // 56 字恰界原样
        assertEquals("b".repeat(56), FilePropertiesText.mediaTitleDisplay582("b".repeat(56)))
        // 57 字中截：首 27 + 省略 + 尾 28 = 56
        val long57 = "head" + "a".repeat(49) + "tail"
        assertEquals(57, long57.length)
        val shown = FilePropertiesText.mediaTitleDisplay582(long57)
        assertEquals(56, shown.length)
        assertEquals("head" + "a".repeat(23) + "…", shown.substring(0, 28))
        assertEquals("a".repeat(24) + "tail", shown.substring(28))
        // 空回空串
        assertEquals("", FilePropertiesText.mediaTitleDisplay582(null))
        assertEquals("", FilePropertiesText.mediaTitleDisplay582("   "))
    }

    @Test fun regression535_449_338_507_427_245() {
        // 535：标签加完整值逐值不变
        assertEquals("上级目录：/sdcard/DCIM", FilePropertiesText.valueRowContentDescription535("上级目录", "/sdcard/DCIM"))
        assertEquals("", FilePropertiesText.valueRowContentDescription535(null, null))
        // 449：中截 56 与可点描述不变
        assertEquals(56, FilePropertiesText.middleTruncate449("/" + "a".repeat(100), 56).length)
        assertEquals("所有者，可点击修改", FilePropertiesText.clickableRowDesc449("所有者", true))
        assertEquals("", FilePropertiesText.clickableRowDesc449("所有者", false))
        // 338：行数分档不变
        assertEquals(1, FilePropertiesText.displayLineCount338("x".repeat(56)))
        assertEquals(2, FilePropertiesText.displayLineCount338("x".repeat(120)))
        assertEquals(3, FilePropertiesText.displayLineCount338("x".repeat(121)))
        // 507：同名（含去扩展名）整行省略、真标题保留
        assertFalse(FilePropertiesText.shouldShowMediaTitle507("song", "song.mp3"))
        assertTrue(FilePropertiesText.shouldShowMediaTitle507("夜曲", "song.mp3"))
        // 427：父目录 57 字中截共 56
        val out57 = FilePropertiesText.parentDisplay427("a".repeat(57))
        assertEquals(56, out57.length)
        assertEquals("a".repeat(27) + "…" + "a".repeat(28), out57)
        // 245：短名相等省名称行、长名保留
        assertTrue(FilePropertiesText.shouldOmitNameRow("photo.jpg", "photo.jpg"))
        assertFalse(FilePropertiesText.shouldOmitNameRow("a".repeat(29), "a".repeat(29)))
    }
}
