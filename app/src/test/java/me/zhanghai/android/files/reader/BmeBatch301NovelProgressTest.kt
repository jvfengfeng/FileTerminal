package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch301NovelProgressTest {

    @Test fun overallPercentIncludesWithinChapter() {
        // 手工核算：10 章，当前第 2 章（0 基）章内 0 时同旧口径 20；章内 0.5 时 (2.5 乘 100 除 10) 为 25 整数 ceil 25；章内 0.01 时 ceil(20.1) 为 21
        assertEquals(20, ChapterProgress.percent(2, 10))
        assertEquals(20, ChapterProgress.overallPercent(2, 10, 0f))
        assertEquals(25, ChapterProgress.overallPercent(2, 10, 0.5f))
        assertEquals(21, ChapterProgress.overallPercent(2, 10, 0.01f))
        assertEquals(100, ChapterProgress.overallPercent(9, 10, 1f))
        assertEquals(99, ChapterProgress.overallPercent(9, 10, 0.9f))
    }

    @Test fun overallPercentBoundsAndFallbacks() {
        assertEquals(0, ChapterProgress.overallPercent(0, 0, 0.5f))
        assertEquals(0, ChapterProgress.overallPercent(0, 10, Float.NaN))
        assertEquals(0, ChapterProgress.overallPercent(0, 10, -1f))
        assertEquals(10, ChapterProgress.overallPercent(0, 10, 2f))
        assertEquals(90, ChapterProgress.overallPercent(99, 10, 0f))
        assertEquals(100, ChapterProgress.overallPercent(99, 10, 1f))
    }
}
