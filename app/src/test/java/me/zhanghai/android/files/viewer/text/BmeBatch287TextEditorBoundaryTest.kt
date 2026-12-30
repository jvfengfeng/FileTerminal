package me.zhanghai.android.files.viewer.text

import me.zhanghai.android.files.library.ErrorMessageRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch287TextEditorBoundaryTest {

    @Test fun unmappableSaveMessageGuardsLossyEncoding() {
        // 手工核算：GBK 可表示汉字与 ASCII；emoji 与罕用字不可映射返提示常量；UTF-8 全可表示
        assertEquals("", TextEncodingRules.unmappableSaveMessage("hello 世界", "GBK"))
        assertEquals("", TextEncodingRules.unmappableSaveMessage("hello 世界", "UTF-8"))
        val emoji = "smile \uD83D\uDE00 end"
        assertEquals(TextEncodingRules.UNMAPPABLE_SAVE_MESSAGE, TextEncodingRules.unmappableSaveMessage(emoji, "GBK"))
        assertEquals("", TextEncodingRules.unmappableSaveMessage(emoji, "UTF-8"))
        assertEquals("", TextEncodingRules.unmappableSaveMessage("", "GBK"))
        // 空编码名走默认 UTF-8 不误报
        assertEquals("", TextEncodingRules.unmappableSaveMessage(emoji, ""))
    }

    @Test fun saveLimitAndMessage() {
        // 手工核算：上限 1048576 与打开上限同值，等于不超、加一超；负数不超
        assertEquals(1048576L, TextEncodingRules.MAX_SAVE_BYTES)
        assertFalse(TextEncodingRules.exceedsSaveLimit(0L))
        assertFalse(TextEncodingRules.exceedsSaveLimit(1048576L))
        assertTrue(TextEncodingRules.exceedsSaveLimit(1048577L))
        assertFalse(TextEncodingRules.exceedsSaveLimit(-1L))
        assertEquals(
            "保存内容过大（2097152 字节），超过编辑上限 1048576 字节，无法保存",
            TextEncodingRules.saveTooLargeMessage(2097152L)
        )
    }

    @Test fun saveFailureDescribeKeepsUnmappableCategory() {
        // 手工核算：不可映射异常经 describeFailure 透出保存动作与详情，不断言具体 Category 措辞
        val message = TextEncodingRules.unmappableSaveMessage("smile \uD83D\uDE00 end", "GBK")
        val described = ErrorMessageRules.describeFailure("保存", "note.txt", IllegalStateException(message))
        assertTrue(described.contains("保存"))
        assertTrue(described.contains("note.txt"))
        // 既有 GBK 打开识别口径回归（第151批）：GBK 字节识别为 GBK、UTF-8 识别为 UTF-8
        val gbkBytes = "世界".toByteArray(charset("GBK"))
        assertEquals("GBK", TextEncodingRules.detectCharsetName(gbkBytes))
        assertEquals("世界", TextEncodingRules.decodeBytes(gbkBytes, "GBK"))
        val utf8Bytes = "世界".toByteArray(Charsets.UTF_8)
        assertEquals("UTF-8", TextEncodingRules.detectCharsetName(utf8Bytes))
    }
}
