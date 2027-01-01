package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.media.MediaCardInfoUi381
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch393MediaCardUiTest {

    @Test fun progressLineReadFinished() {
        assertEquals("进度 42%", CardInfoDedup.progressLineText393(42, false))
        assertEquals(6, CardInfoDedup.progressLineText393(42, false).length)
        assertEquals("已读完", CardInfoDedup.progressLineText393(42, true))
        assertEquals(3, CardInfoDedup.progressLineText393(42, true).length)
        assertEquals("已读完", CardInfoDedup.progressLineText393(0, true))
        assertEquals("已读完", CardInfoDedup.progressLineText393(-5, true))
        assertEquals("进度 0%", CardInfoDedup.progressLineText393(0, false))
        assertEquals("已读完 100%", CardInfoDedup.progressLineText393(100, true))
        assertEquals("已读完 100%", CardInfoDedup.progressLineText393(100, false))
        assertEquals("已读完 100%", CardInfoDedup.progressLineText393(150, false))
    }

    @Test fun bottomLineWithReadGate() {
        val fmt: (Long) -> String = { MediaLibraryQuery.formatSpent(it) }
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.bottomLineWithRead393(true, true, false, null, 0L, fmt))
        assertEquals(10, CardInfoDedup.bottomLineWithRead393(true, true, false, null, 0L, fmt).length)
        assertEquals("已读完", CardInfoDedup.bottomLineWithRead393(false, true, false, null, 0L, fmt))
        assertEquals("累计 10分钟", CardInfoDedup.bottomLineWithRead393(false, true, true, null, 600000L, fmt))
        assertEquals("★ 收藏 · 累计 10分钟 · 已读完", CardInfoDedup.bottomLineWithRead393(true, true, false, null, 600000L, fmt))
        assertEquals("★ 收藏 · 读到第 5 章", CardInfoDedup.bottomLineWithRead393(true, false, false, "读到第 5 章", 600000L, fmt))
        assertEquals("★ 收藏 · 读到第 5 章", CardInfoDedup.bottomLine(true, "读到第 5 章", 600000L, fmt))
        assertEquals("", CardInfoDedup.bottomLineWithRead393(false, false, false, null, 0L, fmt))
    }

    @Test fun coverDescriptionOnce() {
        assertEquals("我的小说", MediaCardInfoUi381.coverDescription393("我的小说", true))
        assertNull(MediaCardInfoUi381.coverDescription393("我的小说", false))
        assertNull(MediaCardInfoUi381.coverDescription393("", false))
        assertEquals("保险箱", MediaCardInfoUi381.badgeSide381(true))
        assertEquals("本地", MediaCardInfoUi381.badgeSide381(false))
    }

    @Test fun groupMarkLine() {
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.groupMarkLine393(true, true))
        assertEquals(10, CardInfoDedup.groupMarkLine393(true, true).length)
        assertEquals("★ 收藏", CardInfoDedup.groupMarkLine393(true, false))
        assertEquals(4, CardInfoDedup.groupMarkLine393(true, false).length)
        assertEquals("已读完", CardInfoDedup.groupMarkLine393(false, true))
        assertEquals("", CardInfoDedup.groupMarkLine393(false, false))
        assertEquals("进度 42%", CardInfoDedup.percentText(42))
        assertTrue(CardInfoDedup.isFinished(100))
    }
}
