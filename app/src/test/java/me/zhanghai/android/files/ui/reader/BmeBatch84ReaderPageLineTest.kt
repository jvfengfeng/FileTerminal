package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch84ReaderPageLineTest {

    @Test fun mergedPriority() {
        // 时间与页数并存：只保留预计时间（叠显重复）
        assertEquals("5 / 20 · 约 10 分钟", ReaderPageLine.merged(4, 20, "还剩 15 页", "约 10 分钟"))
        // 只有页数：用页数
        assertEquals("5 / 20 · 还剩 15 页", ReaderPageLine.merged(4, 20, "还剩 15 页", ""))
        assertEquals("5 / 20 · 还剩 15 页", ReaderPageLine.merged(4, 20, "还剩 15 页", "  "))
        // 都空：只页码
        assertEquals("5 / 20", ReaderPageLine.merged(4, 20, "", ""))
        // 首页/末页与钳制
        assertEquals("1 / 20", ReaderPageLine.merged(0, 20, "", ""))
        assertEquals("20 / 20", ReaderPageLine.merged(19, 20, "", ""))
        assertEquals("20 / 20", ReaderPageLine.merged(99, 20, "", ""))
        assertEquals("1 / 20", ReaderPageLine.merged(-3, 20, "", ""))
        // 无总页：空串
        assertEquals("", ReaderPageLine.merged(0, 0, "还剩 15 页", "约 10 分钟"))
        // 尾部去首尾空白
        assertEquals("5 / 20 · 约 10 分钟", ReaderPageLine.merged(4, 20, "", " 约 10 分钟 "))
    }

    @Test fun overflowKeys() {
        assertEquals(listOf("导出本页", "加入分组"), ReaderPageLine.mangaTopOverflowKeys())
        assertEquals(listOf("大纲目录", "页面缩略图"), ReaderPageLine.pdfTopOverflowKeys())
        assertTrue(ReaderPageLine.mangaTopOverflowKeys().contains("加入分组"))
        assertTrue(ReaderPageLine.pdfTopOverflowKeys().contains("页面缩略图"))
    }
}