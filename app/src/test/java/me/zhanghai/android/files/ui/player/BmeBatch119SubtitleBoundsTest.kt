package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch119SubtitleBoundsTest {

    @Test fun sanitizeRangeClampsBrokenCues() {
        // 负开始钳 0；end<start 钳到 start 后再兜 1 秒；正常区间原样；零时长兜 1 秒
        assertArrayEq(longArrayOf(0L, 1000L), SubtitleTimeShift.sanitizeRange(-5L, 0L))
        assertArrayEq(longArrayOf(1000L, 2000L), SubtitleTimeShift.sanitizeRange(1000L, 500L))
        assertArrayEq(longArrayOf(1000L, 4000L), SubtitleTimeShift.sanitizeRange(1000L, 4000L))
        assertArrayEq(longArrayOf(1000L, 2000L), SubtitleTimeShift.sanitizeRange(1000L, 1000L))
        assertArrayEq(longArrayOf(0L, 1000L), SubtitleTimeShift.sanitizeRange(0L, 0L))
    }

    @Test fun shiftedCueNeverEmptyOrReversed() {
        // 复算口径（与 sanitizeRange/BmeBatch63Test 统一）：s=max(0,start+offset)、e=max(s,end+offset)、e<=s 时兜 e=s+1000
        // (1000,1000,-500)：s=500、e=500=max(s,500) → e<=s 兜 [500,1500]（起点未被负偏移钳到 0）
        assertArrayEq(longArrayOf(500L, 1500L), SubtitleTimeShift.shiftedCue(1000L, 1000L, -500))
        assertArrayEq(longArrayOf(0L, 500L), SubtitleTimeShift.shiftedCue(1000L, 2000L, -1500))
        assertArrayEq(longArrayOf(1500L, 4500L), SubtitleTimeShift.shiftedCue(1000L, 4000L, 500))
        assertArrayEq(longArrayOf(0L, 1000L), SubtitleTimeShift.shiftedCue(0L, 0L, 0))
    }

    @Test fun parseCuesRepairsZeroDuration() {
        // end==start 的损坏 cue：parseTimeLine 放行、入列时钳为 1 秒区间而非丢条目或留空区间
        val srt = "1\n00:00:01,000 --> 00:00:01,000\n你好\n\n2\n00:00:02,000 --> 00:00:05,000\n世界\n"
        val cues = SubtitleSearch.parseCues(srt, false)
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(2000L, cues[0].endMs)
        assertEquals("你好", cues[0].text)
        assertEquals(2000L, cues[1].startMs)
        assertEquals(5000L, cues[1].endMs)
        assertTrue(cues.all { it.endMs > it.startMs })
    }

    @Test fun delayExtremesClampAndSnap() {
        // 延迟极值钳制 ±5000 且 500 步进对齐（restore 与 step 同口径）
        assertEquals(-5000, SubtitleDelay.clamp(Int.MIN_VALUE))
        assertEquals(5000, SubtitleDelay.clamp(Int.MAX_VALUE))
        assertEquals(5000, SubtitleDelay.snap(99999))
        assertEquals(-5000, SubtitleDelay.snap(-99999))
        assertEquals(5000, SubtitleDelay.step(5000, 1))
        assertEquals(-5000, SubtitleDelay.step(-5000, -1))
        assertEquals(5000, SubtitleDelay.restore(true, 99999L))
        assertEquals(0, SubtitleDelay.restore(false, 3000L))
    }

    @Test fun trackOverrideCountForSwitchReset() {
        assertEquals(0, SubtitleSourceMode.overrideCountOnSwitch(0, 0))
        assertEquals(2, SubtitleSourceMode.overrideCountOnSwitch(1, 1))
        assertEquals(1, SubtitleSourceMode.overrideCountOnSwitch(1, 0))
        assertEquals(3, SubtitleSourceMode.overrideCountOnSwitch(2, 1))
        // 模式判定回归：切集复位到 NONE 三轨皆不选
        assertEquals(false, SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_NONE, true, true))
        assertEquals(false, SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_NONE, false, true))
    }

    private fun assertArrayEq(expected: LongArray, actual: LongArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) assertEquals("idx=$i", expected[i], actual[i])
    }
}
