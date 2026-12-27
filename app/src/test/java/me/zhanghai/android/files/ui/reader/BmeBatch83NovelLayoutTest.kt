package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch83NovelLayoutTest {

    @Test fun topOverflowAndResident() {
        assertEquals(listOf("笔记列表", "加入分组"), NovelTopInfo.topOverflowKeys())
        assertEquals(
            listOf("添加书签", "书签列表", "记笔记", "全文搜索", "目录", "听书", "自动滚动", "更多", "设置"),
            NovelTopInfo.residentTopKeys()
        )
        assertTrue(NovelTopInfo.residentTopKeys().contains("目录"))
        assertTrue(NovelTopInfo.topOverflowKeys().contains("加入分组"))
    }

    @Test fun subtitleDedup() {
        assertEquals("第 12 章 风起", NovelTopInfo.subtitleText("长安的荔枝", "第 12 章 风起"))
        assertEquals("第 12 章 风起", NovelTopInfo.subtitleText("长安的荔枝", "  第 12 章 风起 "))
        // 章节名与书名相同：不渲染第二行
        assertEquals("", NovelTopInfo.subtitleText("第一章", "第一章"))
        assertEquals("", NovelTopInfo.subtitleText("书名", "  书名 "))
        // 章节名为空：不渲染
        assertEquals("", NovelTopInfo.subtitleText("长安的荔枝", ""))
        assertEquals("", NovelTopInfo.subtitleText("长安的荔枝", "   "))
        // 书名为空、章节非空：章节名照常显示
        assertEquals("第一章", NovelTopInfo.subtitleText("", "第一章"))
    }

    @Test fun hintPadding() {
        assertEquals(600, NovelTopInfo.hintBottomPaddingDp(true))
        assertEquals(48, NovelTopInfo.hintBottomPaddingDp(false))
    }
}