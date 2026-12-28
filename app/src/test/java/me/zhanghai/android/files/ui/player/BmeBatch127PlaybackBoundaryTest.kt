package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第127批 视频倍速/睡眠定时/A-B/连播边界纯逻辑单测（手工复算见注释）。 */
class BmeBatch127PlaybackBoundaryTest {

    @Test fun sleepTimerFreezesWhilePaused() {
        // 场景手工复算：t=0 设定15分钟 -> deadline=900000；t=600000(10分钟)暂停 -> 冻结剩余 300000；
        // 任意久后恢复（如 t=1200000）-> deadline=1500000；暂停中 shouldFireOnPoll 恒 false（旧墙钟口径恢复即误判到时）
        val deadline0 = SleepTimer.resumeDeadlineMs(SleepTimer.initialRemainingMs(15), 0L)
        assertEquals(900000L, deadline0)
        assertEquals(300000L, SleepTimer.freezeRemainingMs(deadline0, 600000L))
        assertEquals(1500000L, SleepTimer.resumeDeadlineMs(300000L, 1200000L))
        assertFalse(SleepTimer.shouldFireOnPoll(900000L, 1200000L, false))
        assertTrue(SleepTimer.shouldFireOnPoll(1500000L, 1500000L, true))
        assertFalse(SleepTimer.shouldFireOnPoll(1500000L, 1499999L, true))
        // 未启用/已到时冻结：0 截止 remaining -1、resume 回 0；过期冻结回 0 且恢复即到期（正在播放才触发）
        assertEquals(-1L, SleepTimer.freezeRemainingMs(0L, 999L))
        assertEquals(0L, SleepTimer.resumeDeadlineMs(-1L, 999L))
        assertEquals(0L, SleepTimer.freezeRemainingMs(1000L, 1500L))
        assertTrue(SleepTimer.shouldFireOnPoll(SleepTimer.resumeDeadlineMs(0L, 2000L), 2000L, true))
        // 暂停中设档：initialRemaining 全额、截止待恢复播放重建；关/播完本集回 -1
        assertEquals(900000L, SleepTimer.initialRemainingMs(15))
        assertEquals(1800000L, SleepTimer.initialRemainingMs(30))
        assertEquals(-1L, SleepTimer.initialRemainingMs(0))
        assertEquals(-1L, SleepTimer.initialRemainingMs(-1))
        // 既有口径回归（Batch53 锁定值不变）
        assertEquals(900000L, SleepTimer.durationMs(15))
        assertEquals(500L, SleepTimer.remainingMs(1500L, 1000L))
    }

    @Test fun segmentLoopClampedToDuration() {
        // 手工复算：dur=12000 时 B=15000 钳到 12000；A=13000 钳到 12000 后 B<=A 无效；dur<=0 不钳制保持旧口径
        assertEquals(5000L to 12000L, VideoSegmentLoop.clampABToDuration(5000L, 15000L, 12000L))
        assertEquals(5000L to 8000L, VideoSegmentLoop.clampABToDuration(5000L, 8000L, 12000L))
        assertEquals(11000L to 12000L, VideoSegmentLoop.clampABToDuration(11000L, 15000L, 12000L))
        assertEquals(12000L to 12000L, VideoSegmentLoop.clampABToDuration(13000L, 15000L, 12000L))
        assertEquals(5000L to 15000L, VideoSegmentLoop.clampABToDuration(5000L, 15000L, 0L))
        // CI #228 手工复算：A 未设(-1)不钳、已设 B=15000 在 dur=12000 下钳到 12000 -> (-1,12000)
        assertEquals(-1L to 12000L, VideoSegmentLoop.clampABToDuration(-1L, 15000L, 12000L))
        // acceptedBInDuration：钳后 B>A 才接受并回钳制值；A 未设/钳后相等回 UNSET
        assertEquals(12000L, VideoSegmentLoop.acceptedBInDuration(5000L, 15000L, 12000L))
        assertEquals(8000L, VideoSegmentLoop.acceptedBInDuration(5000L, 8000L, 12000L))
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.acceptedBInDuration(13000L, 15000L, 12000L))
        assertEquals(VideoSegmentLoop.UNSET, VideoSegmentLoop.acceptedBInDuration(-1L, 8000L, 12000L))
        assertEquals(15000L, VideoSegmentLoop.acceptedBInDuration(5000L, 15000L, 0L))
        // 钳后片段可达终点：pos=12000>=B=12000 触发回跳
        val seg = VideoSegmentLoop.activeSegment(5000L, 12000L)
        assertTrue(VideoSegmentLoop.shouldLoopBack(12000L, seg, true, false))
    }

    @Test fun speedAndQueueRegression() {
        // 倍速恢复（既有口径手工复算）：极值钳最近端点、非有限回默认、四舍五入到最近档（1.13 最近 1.25 差 .12 vs 1.0 差 .13）
        assertEquals(3.0f, PlaybackSpeed.restore(99f), 0.0001f)
        assertEquals(0.5f, PlaybackSpeed.restore(0.01f), 0.0001f)
        assertEquals(1.0f, PlaybackSpeed.restore(Float.NaN), 0.0001f)
        assertEquals(1.0f, PlaybackSpeed.restore(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1.25f, PlaybackSpeed.restore(1.13f), 0.0001f)
        assertEquals(1.0f, PlaybackSpeed.restore(1.12f), 0.0001f)
        // 长按加速：原速 3.0 按下不降速、松开保持；原速 NaN 按默认 1.0 提速到 2.0
        val c = LongPressSpeed.Controller(3.0f)
        assertEquals(3.0f, c.onPress(), 0.0001f)
        assertEquals(3.0f, c.onRelease(), 0.0001f)
        assertEquals(2.0f, LongPressSpeed.speedWhilePressed(Float.NaN), 0.0001f)
        // 连播尾集/单集：shouldAdvance 仅 AUTO_NEXT 且非尾集时 true（手工复算索引）
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 3))
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 1, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 2, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 1))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.OFF, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.LOOP_ONE, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, -1, 3))
        // 三态互斥：循环优先于连播
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(true, true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(true, false))
        assertEquals(VideoPlayMode.OFF, VideoAutoNext.effectiveMode(false, false))
    }
}
