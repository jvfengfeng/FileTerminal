package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch88DialogTextTest {

    @Test fun ellipsize() {
        assertEquals("", DialogText.ellipsizeOneLine(""))
        assertEquals("abc", DialogText.ellipsizeOneLine("abc"))
        assertEquals("abc", DialogText.ellipsizeOneLine("abc", 3))
        // limit=5: 超1字符 -> 前4 + …
        assertEquals("abcd…", DialogText.ellipsizeOneLine("abcdeX", 5))
        assertEquals(5, DialogText.ellipsizeOneLine("abcdeX", 5).length)
        // 默认28：28字符原样、29字符截到28（含省略号）
        val s28 = "a".repeat(28)
        assertEquals(s28, DialogText.ellipsizeOneLine(s28))
        val out29 = DialogText.ellipsizeOneLine("a".repeat(29))
        assertEquals(28, out29.length)
        assertTrue(out29.endsWith("…"))
        // limit<2 钳到2
        assertEquals("a…", DialogText.ellipsizeOneLine("abc", 1))
    }

    @Test fun dangerous() {
        assertTrue(DialogText.isDangerousLabel("彻底删除"))
        assertTrue(DialogText.isDangerousLabel("确定彻底删除此项"))
        assertTrue(DialogText.isDangerousLabel("清空回收站"))
        assertTrue(DialogText.isDangerousLabel("一键清空过期条目（3）"))
        assertTrue(DialogText.isDangerousLabel("删除"))
        assertTrue(DialogText.isDangerousLabel(" 清除 "))
        assertTrue(DialogText.isDangerousLabel("移出媒体库"))
        assertTrue(DialogText.isDangerousLabel("删除回滚副本"))
        assertFalse(DialogText.isDangerousLabel("移入回收站"))
        assertFalse(DialogText.isDangerousLabel("恢复"))
        assertFalse(DialogText.isDangerousLabel("取消"))
        assertFalse(DialogText.isDangerousLabel(""))
        assertFalse(DialogText.isDangerousLabel(null))
    }

    @Test fun dedupTitle() {
        assertEquals("确定继续吗？其中全部条目将被彻底删除。",
            DialogText.dedupTitleFromBody("清空回收站", "确定清空回收站吗？其中全部条目将被彻底删除。"))
        assertEquals("确定彻底删除吗？不可恢复。",
            DialogText.dedupTitleFromBody("彻底删除", "确定彻底删除吗？不可恢复。"))
        // 未重复原样
        assertEquals("确定按此整理吗？", DialogText.dedupTitleFromBody("整理", "确定按此整理吗？"))
        assertEquals("确定清空吗？", DialogText.dedupTitleFromBody("", "确定清空吗？"))
        // 标题含空格先 trim
        assertEquals("确定继续吗？吗？", DialogText.dedupTitleFromBody(" 清空 ", "确定清空吗？"))
    }

    private fun String.repeat(n: Int): String {
        val sb = StringBuilder()
        var i = 0
        while (i < n) { sb.append(this); i++ }
        return sb.toString()
    }

    @Test fun emptyAndLoading() {
        assertEquals("输入关键词后开始搜索。", DialogText.searchEmptyLine(true, false))
        assertEquals("输入关键词后开始搜索。", DialogText.searchEmptyLine(true, true))
        assertEquals("没有匹配的条目，可换个关键词试试。", DialogText.searchEmptyLine(false, true))
        assertEquals("", DialogText.searchEmptyLine(false, false))
        assertEquals("加载中…", DialogText.loadingLine(""))
        assertEquals("正在加载媒体文件…", DialogText.loadingLine("媒体文件"))
        assertEquals("确定删除", DialogText.dangerConfirmLabel("确定删除"))
        assertEquals("删除", DialogText.dangerConfirmLabel(" 删除 "))
    }
}