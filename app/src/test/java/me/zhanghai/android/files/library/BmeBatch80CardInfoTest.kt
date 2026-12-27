package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch80CardInfoTest {

    private fun fmt(ms: Long): String = MediaLibraryQuery.formatSpent(ms)

    @Test fun bottomLineDedupPriority() {
        // 收藏 + 进度：同行两段，不带累计（与进度条百分比不重复）
        assertEquals(
            "★ 收藏 · 读到第 5 章",
            CardInfoDedup.bottomLine(true, "读到第 5 章", 600000L) { fmt(it) }
        )
        // 仅进度：只进度摘要
        assertEquals(
            "读到第 5 章",
            CardInfoDedup.bottomLine(false, "读到第 5 章", 600000L) { fmt(it) }
        )
        // 无进度有累计：回退累计；600000ms=600s -> 10分钟
        assertEquals(
            "累计 10分钟",
            CardInfoDedup.bottomLine(false, null, 600000L) { fmt(it) }
        )
        // 收藏无进度有累计：收藏 + 累计
        assertEquals(
            "★ 收藏 · 累计 10分钟",
            CardInfoDedup.bottomLine(true, "", 600000L) { fmt(it) }
        )
        // 全空：空串
        assertEquals("", CardInfoDedup.bottomLine(false, null, 0L) { fmt(it) })
        assertEquals("", CardInfoDedup.bottomLine(false, "  ", 0L) { fmt(it) })
    }

    @Test fun hasBottomLine() {
        assertTrue(CardInfoDedup.hasBottomLine(true, null, 0L))
        assertTrue(CardInfoDedup.hasBottomLine(false, "看到 01:23", 0L))
        assertTrue(CardInfoDedup.hasBottomLine(false, null, 1000L))
        assertFalse(CardInfoDedup.hasBottomLine(false, null, 0L))
        assertFalse(CardInfoDedup.hasBottomLine(false, "  ", 0L))
        assertFalse(CardInfoDedup.hasBottomLine(false, "", -1L))
    }

    @Test fun percentTextAndFinished() {
        assertEquals("进度 42%", CardInfoDedup.percentText(42))
        assertEquals("已读完 100%", CardInfoDedup.percentText(100))
        assertEquals("已读完 100%", CardInfoDedup.percentText(150))
        assertEquals("进度 0%", CardInfoDedup.percentText(-5))
        assertTrue(CardInfoDedup.isFinished(100))
        assertFalse(CardInfoDedup.isFinished(99))
        assertEquals("10分钟", CardInfoDedup.formatSpentMs(600000L))
        assertEquals("0秒", CardInfoDedup.formatSpentMs(0L))
    }
}