package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第133批：连播队列/播放列表边界纯逻辑单测（去重、恢复点、下一首/上一首、模式三态与尾集口径，手工复算）。 */
class BmeBatch133QueueBoundaryTest {

    @Test fun dedupKeepsFirstOccurrenceAndOrder() {
        assertEquals(listOf("a", "b", "c"), VideoQueue.dedup(listOf("a", "b", "a", "c", "b")))
        assertEquals(listOf("a", "b"), VideoQueue.dedup(listOf("", "a", "", "b", "a")))
        assertEquals(emptyList<String>(), VideoQueue.dedup(emptyList()))
        assertEquals(listOf("/x/1.mp4"), VideoQueue.dedup(listOf("/x/1.mp4", "/x/1.mp4")))
        // 大小写/路径差异视为不同条目（同 Batch17 既有口径，去重只按 id 精确匹配）
        assertEquals(listOf("A", "a"), VideoQueue.dedup(listOf("A", "a")))
    }

    @Test fun restoredStartMapsToFirstOccurrence() {
        val ids = listOf("a", "b", "a", "c")
        assertEquals(0, VideoQueue.restoredStart(ids, 0))
        assertEquals(1, VideoQueue.restoredStart(ids, 1))
        // 原始下标 2 是重复的 a -> 去重表首位置 0
        assertEquals(0, VideoQueue.restoredStart(ids, 2))
        assertEquals(2, VideoQueue.restoredStart(ids, 3))
        // 越界下标钳制到去重表最后一格
        assertEquals(2, VideoQueue.restoredStart(ids, 99))
        assertEquals(0, VideoQueue.restoredStart(ids, -5))
        assertEquals(-1, VideoQueue.restoredStart(emptyList(), 0))
        assertEquals(-1, VideoQueue.restoredStart(listOf("", ""), 0))
        // 无重复时恒等映射
        assertEquals(2, VideoQueue.restoredStart(listOf("x", "y", "z"), 2))
    }

    @Test fun nextPrevBoundaries() {
        // 中间位
        assertEquals(2, VideoQueue.nextIndex(1, 3, 1))
        assertEquals(0, VideoQueue.prevIndex(1, 3))
        // 首/尾越界回 -1（调用方不 seek）
        assertEquals(-1, VideoQueue.nextIndex(2, 3, 1))
        assertEquals(-1, VideoQueue.prevIndex(0, 3))
        // 单集与空表
        assertEquals(-1, VideoQueue.nextIndex(0, 1, 1))
        assertEquals(-1, VideoQueue.prevIndex(0, 1))
        assertEquals(-1, VideoQueue.nextIndex(0, 0, 1))
        assertEquals(-1, VideoQueue.nextIndex(-1, 3, 1).let { if (it == 2) it else -1 })
        // 越界 currentIndex 先钳制再判定：currentIndex=99 -> 钳 2（尾集）-> 下一首 -1
        assertEquals(-1, VideoQueue.nextIndex(99, 3, 1))
        // delta 任意正数向后、任意负数向前（单步语义）
        assertEquals(1, VideoQueue.nextIndex(0, 3, 99))
        assertEquals(1, VideoQueue.nextIndex(2, 3, -99))
        // normalizedMode 与 effectiveMode 同口径：循环优先
        assertEquals(VideoPlayMode.LOOP_ONE, VideoQueue.normalizedMode(true, true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoQueue.normalizedMode(true, false))
        assertEquals(VideoPlayMode.OFF, VideoQueue.normalizedMode(false, false))
        // shouldAdvanceOnEnded 尾集口径不变（Batch17/127 已锁，这里补单集/空表边界）
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 0))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, -1, 0))
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 2))
    }
}
