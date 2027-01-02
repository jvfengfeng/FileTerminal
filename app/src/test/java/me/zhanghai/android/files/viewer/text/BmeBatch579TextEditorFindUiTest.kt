package me.zhanghai.android.files.viewer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第579批：文本编辑器查找/替换界面复查纯逻辑（手工核算）。
// 核查结论前置：文本编辑器本身无查找栏、替换栏、上一处与下一处、匹配计数、大小写与整词开关、
// 全部替换确认（第390与436批已核查，本批不硬造新大功能）；真实查找面为小说全文搜索对话框，
// 本批只收口其字段清空反馈与编辑器正文及加载圈读屏。
// 1) searchClearVisible579：全文搜索字段原文非空（含纯空白）显清空钮，空与 null 不显。
// 2) editorBodyContentDescription579：正文讲解名带经 displayTitle 截断的文件名，空名回裸名。
// 3) loadingContentDescription579：加载圈恒回文本加载中。
// 既有回归：436 无命中长词、470 之外既有计数与行描述、390 保存钮三档、421 行数词。
class BmeBatch579TextEditorFindUiTest {

    @Test fun searchClearVisible579() {
        // 空与 null 不显
        assertFalse(TextEncodingRules.searchClearVisible579(null))
        assertFalse(TextEncodingRules.searchClearVisible579(""))
        // 任一字符（含纯空白与长词首字）显，与目录搜索字段非空即显同源
        assertTrue(TextEncodingRules.searchClearVisible579("星"))
        assertTrue(TextEncodingRules.searchClearVisible579(" "))
        assertTrue(TextEncodingRules.searchClearVisible579("  推开门  "))
        assertTrue(TextEncodingRules.searchClearVisible579("x".repeat(41)))
    }

    @Test fun editorBodyDescription579() {
        // 空名与空白名回裸「文本编辑区」五字
        assertEquals("文本编辑区", TextEncodingRules.editorBodyContentDescription579(null))
        assertEquals(5, TextEncodingRules.editorBodyContentDescription579(null).length)
        assertEquals("文本编辑区", TextEncodingRules.editorBodyContentDescription579(""))
        assertEquals("文本编辑区", TextEncodingRules.editorBodyContentDescription579("   "))
        // 短名整句：前缀「文本编辑区：」六字加名
        assertEquals("文本编辑区：a.log", TextEncodingRules.editorBodyContentDescription579("a.log"))
        assertEquals(11, TextEncodingRules.editorBodyContentDescription579("a.log").length)
        assertEquals("文本编辑区：推开门.txt", TextEncodingRules.editorBodyContentDescription579("推开门.txt"))
        // 长名走 displayTitle 同源截断：总名 28 字、前缀 6 字共 34 字，且带完整扩展名 .log
        val longName = "abcdefghijklmnopqrstuvwx".repeat(2) + ".log"
        val desc579 = TextEncodingRules.editorBodyContentDescription579(longName)
        assertEquals(34, desc579.length)
        assertTrue(desc579.endsWith(".log"))
        assertTrue(desc579.startsWith("文本编辑区：" + "\u2026"))
    }

    @Test fun loadingDescription579() {
        assertEquals("文本加载中", TextEncodingRules.loadingContentDescription579())
        assertEquals(5, TextEncodingRules.loadingContentDescription579().length)
    }

    @Test fun regression436_390_421() {
        // 436：无命中长词截断（41 字回 39 字加省略号，整句 46 字）与短词原样不变
        assertEquals("没有找到「abc」", TextEncodingRules.searchNoHitText436("abc"))
        assertEquals("没有找到「" + "y".repeat(39) + "\u2026」", TextEncodingRules.searchNoHitText436("y".repeat(41)))
        // 390：保存钮讲解名三档不变
        assertEquals("正在保存", TextEncodingRules.saveButtonStateDescription390(false, true))
        assertEquals("可点击", TextEncodingRules.saveButtonStateDescription390(true, false))
        assertEquals("请稍候", TextEncodingRules.saveButtonStateDescription390(false, false))
        // 421：行数词与未保存词不变
        assertEquals("3 行", TextEncodingRules.lineCountLabel421(3))
        assertEquals("未保存", TextEncodingRules.unsavedWord421(true))
        assertEquals("", TextEncodingRules.unsavedWord421(false))
    }
}
