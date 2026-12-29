package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.ChapterProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch235NovelReaderDedupTest {

    @Test fun hintPaddingDynamic() {
        // 关闭设置面板恒例：48dp 与旧单参口径一致
        assertEquals(48, NovelTopInfo.hintBottomPaddingDp(false, 0, 0))
        assertEquals(48, NovelTopInfo.hintBottomPaddingDp(false, 56, 520))
        // 打开时：max(上限,520)+48+32；上限 520 -> 600（与旧固定值一致）；上限 400 -> 仍以 520 兜底 600；上限 560 -> 640
        assertEquals(600, NovelTopInfo.hintBottomPaddingDp(true, 56, 520))
        assertEquals(600, NovelTopInfo.hintBottomPaddingDp(true, 56, 400))
        assertEquals(640, NovelTopInfo.hintBottomPaddingDp(true, 56, 560))
        // 负数入参钳 0：上限钳后仍以 520 兜底
        assertEquals(600, NovelTopInfo.hintBottomPaddingDp(true, -10, -5))
    }

    @Test fun chapterSubtitleHintGate() {
        // 提示期间抑制副行；非提示期沿用 subtitleText 去重口径
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", true))
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("第一章", "第一章", false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "", false))
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("", "第一章", false))
    }

    @Test fun tocSuffixTextDedup() {
        assertEquals("（当前）", ChapterProgress.suffixText(ChapterProgress.State.CURRENT))
        assertEquals("（已读）", ChapterProgress.suffixText(ChapterProgress.State.READ))
        assertEquals("", ChapterProgress.suffixText(ChapterProgress.State.UNREAD))
        // 既有 marker 与 label 口径不变（单测复核）
        assertEquals("● ", ChapterProgress.marker(ChapterProgress.State.CURRENT))
        assertEquals("当前", ChapterProgress.label(ChapterProgress.State.CURRENT))
    }
}
