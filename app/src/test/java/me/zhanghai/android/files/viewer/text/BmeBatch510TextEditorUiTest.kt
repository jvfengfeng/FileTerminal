package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第510批：文本查看/编辑器纯逻辑（手工核算）。
// 1) 真实脏状态：与已保存文本逐字比较，改回原文回干净；空与 null 同源；首尾空白不归一。
// 2) 保存成功句：带截断文件名（与失败 Toast 同 displayTitle 径），空名回纯「已保存」。
// 3) 可编辑态：仅 success 就绪可编辑，loading/error/null 均不可编辑。
// 4) 行数指示：就绪且有文本才显，加载/错误/空均不显；标签走既有行数口径。
// 既有口径回归：241 标题截断保扩展名、390 副标题状态与保存按钮描述、421 行数与未保存词、
// 436 副标题上限保状态尾段、287 不可映射与超限拦截文案、错误短文案 80 字省略。
class BmeBatch510TextEditorUiTest {

    @Test fun isDirtyVsSaved510() {
        // 逐字一致干净
        assertFalse(TextEncodingRules.isDirtyVsSaved510("你好世界", "你好世界"))
        assertFalse(TextEncodingRules.isDirtyVsSaved510("", ""))
        assertFalse(TextEncodingRules.isDirtyVsSaved510(null, null))
        assertFalse(TextEncodingRules.isDirtyVsSaved510(null, ""))
        assertFalse(TextEncodingRules.isDirtyVsSaved510("", null))
        assertFalse(TextEncodingRules.isDirtyVsSaved510("line1\nline2", "line1\nline2"))
        // 任一字不同为脏（追加、删改、仅空白差均不归一）
        assertTrue(TextEncodingRules.isDirtyVsSaved510("你好世界!", "你好世界"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510("你好", "你好世界"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510("你好世界 ", "你好世界"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510(" 你好世界", "你好世界"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510("line1\nline2\n", "line1\nline2"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510("", "x"))
        assertTrue(TextEncodingRules.isDirtyVsSaved510("x", ""))
    }

    @Test fun saveSuccessToast510() {
        // 短名整句带名：外层 2 字加书名号 2 字共 4 字加名与句尾（手工复算）
        assertEquals("已保存「a.log」", TextEncodingRules.saveSuccessToast510("a.log"))
        assertEquals(9, TextEncodingRules.saveSuccessToast510("a.log").length)
        // 空名与空白名回纯已保存句（与 421 旧句同口径）
        assertEquals("已保存", TextEncodingRules.saveSuccessToast510(null))
        assertEquals("已保存", TextEncodingRules.saveSuccessToast510(""))
        assertEquals("已保存", TextEncodingRules.saveSuccessToast510("   "))
        // 长名走 displayTitle 截断（28 字省略保扩展名），成功句外框 4 字共 32 字
        val long510 = TextEncodingRules.saveSuccessToast510("a".repeat(40) + ".txt")
        assertEquals(32, long510.length)
        assertTrue(long510.startsWith("已保存「"))
        assertTrue(long510.endsWith(".txt」"))
    }

    @Test fun editableAndLineIndicator510() {
        assertTrue(TextEncodingRules.isEditable510("success"))
        assertFalse(TextEncodingRules.isEditable510("loading"))
        assertFalse(TextEncodingRules.isEditable510("error"))
        assertFalse(TextEncodingRules.isEditable510(null))
        assertFalse(TextEncodingRules.isEditable510(""))
        assertFalse(TextEncodingRules.isEditable510("SUCCESS"))
        // 行数指示：就绪且有文本才显
        assertTrue(TextEncodingRules.lineIndicatorVisible510("success", true))
        assertFalse(TextEncodingRules.lineIndicatorVisible510("success", false))
        assertFalse(TextEncodingRules.lineIndicatorVisible510("loading", true))
        assertFalse(TextEncodingRules.lineIndicatorVisible510("error", true))
        assertFalse(TextEncodingRules.lineIndicatorVisible510(null, true))
        // 421 既有「有文本即显」谓词仍在（510 为带状态收紧版，与之并存不改旧口径）
        assertTrue(TextEncodingRules.lineIndicatorVisible421(true))
        assertFalse(TextEncodingRules.lineIndicatorVisible421(false))
    }

    @Test fun regression241TitleAndSubtitle() {
        // 241：标题截断（短名原样、脏星号与长名保扩展名省略）
        assertEquals("a.log", TextEncodingRules.displayTitle("a.log", false))
        assertEquals("*a.log", TextEncodingRules.displayTitle("a.log", true))
        assertEquals(28, TextEncodingRules.displayTitle("a".repeat(40) + ".txt", false).length)
        assertEquals(28, TextEncodingRules.displayTitle("a".repeat(40) + ".txt", true).length)
        // 390：副标题状态尾段与保存按钮描述
        assertEquals("UTF-8", TextEncodingRules.subtitleStateLine390("UTF-8", "ready"))
        assertEquals("UTF-8 · 正在保存", TextEncodingRules.subtitleStateLine390("UTF-8", "running"))
        assertEquals("UTF-8 · 保存失败", TextEncodingRules.subtitleStateLine390("UTF-8", "error"))
        assertEquals("正在保存", TextEncodingRules.saveButtonStateDescription390(false, true))
        assertEquals("可点击", TextEncodingRules.saveButtonStateDescription390(true, false))
        assertEquals("请稍候", TextEncodingRules.saveButtonStateDescription390(false, false))
        // 421：未保存词与副标题组合、行数标签
        assertEquals("未保存", TextEncodingRules.unsavedWord421(true))
        assertEquals("", TextEncodingRules.unsavedWord421(false))
        assertEquals("UTF-8 · 未保存", TextEncodingRules.subtitleWithUnsaved421("UTF-8", "ready", true))
        assertEquals("12 行", TextEncodingRules.lineCountLabel421(12))
        assertEquals("1 行", TextEncodingRules.lineCountLabel421(0))
        // 436：副标题上限保状态尾段（长编码名省略号开头截断编码头）
        assertEquals("UTF-8", TextEncodingRules.subtitleWithCap436("UTF-8", "ready", false))
        assertEquals(24, TextEncodingRules.subtitleWithCap436("x-windows-iso2022jp", "running", true).length)
        assertTrue(TextEncodingRules.subtitleWithCap436("x-windows-iso2022jp", "running", true).endsWith("· 未保存"))
    }

    @Test fun regression287SaveGuardAndErrorText() {
        // 287：UTF-8 可编码普通文本不拦截；GBK 下含表情字符拦截回明确文案
        assertEquals("", TextEncodingRules.unmappableSaveMessage("普通文本 abc", "UTF-8"))
        val blocked510 = TextEncodingRules.unmappableSaveMessage("含😀", "GBK")
        assertEquals(TextEncodingRules.UNMAPPABLE_SAVE_MESSAGE, blocked510)
        assertTrue(blocked510.contains("UTF-8"))
        // 287：超限判定与文案（恰 1 MiB 不超、超 1 回文含两数值）
        assertFalse(TextEncodingRules.exceedsSaveLimit(1024L * 1024L))
        assertTrue(TextEncodingRules.exceedsSaveLimit(1024L * 1024L + 1L))
        assertTrue(TextEncodingRules.saveTooLargeMessage(2000000L).contains("2000000"))
        assertTrue(TextEncodingRules.saveTooLargeMessage(2000000L).contains("1048576"))
        // 错误短文案：未知回通用句、长串 80 字省略收口
        assertEquals("文件打开失败", TextEncodingRules.errorShortText(null))
        assertEquals(80, TextEncodingRules.errorShortText(java.io.IOException("x".repeat(100))).length)
        assertEquals("解码失败", TextEncodingRules.errorShortText(java.io.IOException("解码失败")))
    }
}