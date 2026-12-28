package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第176批：媒体会话与后台播放边界纯逻辑单测（断言手工复算）。
// 上锁释放判定与拔出暂停判定与既有 AudioPlaybackGuard 同口径；本文件纯逻辑无需 Robolectric。
class BmeBatch176AudioSessionGuardTest {

    @Test fun releaseWhenLockedMatchesPauseWhenLocked() {
        // 保险箱且未解锁：释放；其余三组合不释放（与 BmeBatch152AudioGuardTest 的暂停口径手工复算一致）
        assertTrue(AudioPlaybackGuard.shouldReleaseWhenLocked(true, false))
        assertFalse(AudioPlaybackGuard.shouldReleaseWhenLocked(true, true))
        assertFalse(AudioPlaybackGuard.shouldReleaseWhenLocked(false, false))
        assertFalse(AudioPlaybackGuard.shouldReleaseWhenLocked(false, true))
        // 释放判定与暂停判定恒等（回归锁：两函数口径不得漂移）
        for (vault in listOf(true, false)) {
            for (unlocked in listOf(true, false)) {
                assertEquals(
                    AudioPlaybackGuard.shouldPauseWhenLocked(vault, unlocked),
                    AudioPlaybackGuard.shouldReleaseWhenLocked(vault, unlocked)
                )
            }
        }
    }

    @Test fun pauseOnBecomingNoisyMatrix() {
        // 拔出且播放中才停；拔出未播、无拔出播放、无拔出未播均不干预
        assertTrue(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(true, true))
        assertFalse(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(false, true))
        assertFalse(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(true, false))
        assertFalse(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(false, false))
    }
}
