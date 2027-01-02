
package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

// 第566批：视频播放器睡眠定时与AB循环界面 UI 复查纯逻辑（手工核算）。
// 1) VideoSegmentLoop.setPointDescription566/pointStateDescription566：设A/设B 钮讲解名（动作+当前点位）与已设/未设状态。
// 2) VideoSegmentLoop.clearSegmentDescription566：清除片段行动作讲解（前缀+既有 segmentLabel）。
// 3) VideoSegmentLoop.sleepButtonDescription566：睡眠钮讲解名归属（睡眠定时，+buttonText，-1 口径同 label）。
// 既有口径回归：60 段循环判定与标签、53/394 睡眠文案与菜单选中态、562 睡眠钮开关态。
class BmeBatch566PlayerSleepAbUiTest {

    // 与 PlayerActivity.formatPlayTime 同口径的秒级折算（手工复算基准，非被测本体）
    private fun fmt(ms: Long): String {
        val totalSeconds = ms.coerceAtLeast(0L) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        else String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }

    @Test fun setPointDescriptions566() {
        // 已设：动作+当前点位时间（秒级口径：5000ms=00:05、3661000ms=1:01:01）
        assertEquals("设A点，当前00:05", VideoSegmentLoop.setPointDescription566(true, true, 5_000L, ::fmt))
        assertEquals("设B点，当前01:01:01", VideoSegmentLoop.setPointDescription566(false, true, 3_661_000L, ::fmt))
        // 未设：回未设不带时间段（点入参负值不被误报为时间）
        assertEquals("设A点，当前未设", VideoSegmentLoop.setPointDescription566(true, false, -1L, ::fmt))
        assertEquals("设B点，当前未设", VideoSegmentLoop.setPointDescription566(false, false, -1L, ::fmt))
        // 状态两态与讲解同源（已设/未设），与 562 睡眠钮开关态同词分工
        assertEquals("已设", VideoSegmentLoop.pointStateDescription566(true))
        assertEquals("未设", VideoSegmentLoop.pointStateDescription566(false))
    }

    @Test fun clearAndSleepDescriptions566() {
        // 清除行：动作前缀+既有 segmentLabel 本体（四态逐字）
        assertEquals("清除片段，AB 00:05-00:30", VideoSegmentLoop.clearSegmentDescription566(5_000L, 30_000L, ::fmt))
        assertEquals("清除片段，A 00:05", VideoSegmentLoop.clearSegmentDescription566(5_000L, -1L, ::fmt))
        assertEquals("清除片段，B 00:30", VideoSegmentLoop.clearSegmentDescription566(-1L, 30_000L, ::fmt))
        assertEquals("清除片段，AB off", VideoSegmentLoop.clearSegmentDescription566(-1L, -1L, ::fmt))
        // 睡眠钮讲解：归属名+buttonText(-1 口径)；关闭时不再是孤字「定时」
        assertEquals("睡眠定时，定时", VideoSegmentLoop.sleepButtonDescription566(SleepTimer.OFF))
        assertEquals("睡眠定时，播完本集", VideoSegmentLoop.sleepButtonDescription566(SleepTimer.END_OF_EPISODE))
        assertEquals("睡眠定时，定时15分钟", VideoSegmentLoop.sleepButtonDescription566(SleepTimer.MIN_15))
        assertEquals("睡眠定时，定时关", VideoSegmentLoop.sleepButtonDescription566(99))
    }

    @Test fun regression60_53_394_562() {
        // 60：段判定与标签本体不变（566 只给钮/行加读屏，不动循环逻辑）
        assertTrue(VideoSegmentLoop.isActive(5_000L, 30_000L))
        assertFalse(VideoSegmentLoop.isActive(30_000L, 5_000L))
        assertEquals("AB 00:05-00:30", VideoSegmentLoop.segmentLabel(5_000L, 30_000L, ::fmt))
        assertEquals("AB off", VideoSegmentLoop.segmentLabel(-1L, -1L, ::fmt))
        assertEquals("loop on", VideoSegmentLoop.statusLabel(5_000L, 30_000L))
        assertEquals("partial", VideoSegmentLoop.statusLabel(5_000L, -1L))
        assertEquals("loop off", VideoSegmentLoop.statusLabel(-1L, -1L))
        assertTrue(VideoSegmentLoop.shouldLoopBack(30_000L, VideoSegmentLoop.Segment(5_000L, 30_000L), true, false))
        assertFalse(VideoSegmentLoop.shouldLoopBack(30_000L, VideoSegmentLoop.Segment(5_000L, 30_000L), true, true))
        // 53/394：睡眠文案与菜单选中态本体不变
        assertEquals("定时关", SleepTimer.label(SleepTimer.OFF))
        assertEquals("定时15分钟", SleepTimer.label(SleepTimer.MIN_15))
        assertEquals("播完本集", SleepTimer.label(SleepTimer.END_OF_EPISODE))
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
        assertEquals("未选中", SleepTimer.menuStateDescription394(false))
        assertEquals("定时", SleepTimer.buttonText(SleepTimer.OFF, -1L))
        assertEquals("播完本集", SleepTimer.buttonText(SleepTimer.END_OF_EPISODE, -1L))
        // 562：睡眠钮开关态不变（566 讲解名与其并存不同工）
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.MIN_30))
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.END_OF_EPISODE))
        assertEquals("未选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.OFF))
    }
}
