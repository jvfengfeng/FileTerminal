package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch116ThrottleTest {

    @Test fun highWaterNeverGoesBack() {
        // 高水位只前进：回拨不降、正常前进跟随、初始 0 兼容
        assertEquals(5000L, UnlockThrottle.highWaterMs(5000L, 4000L))
        assertEquals(6000L, UnlockThrottle.highWaterMs(5000L, 6000L))
        assertEquals(0L, UnlockThrottle.highWaterMs(0L, 0L))
        assertEquals(5000L, UnlockThrottle.effectiveNowMs(5000L, 4000L))
        assertEquals(6000L, UnlockThrottle.effectiveNowMs(5000L, 6000L))
    }

    @Test fun clockRollbackDoesNotShortenRemaining() {
        // 失败时刻 10000、退避后到期 11000（1 秒退避口径示例）；2 秒后墙钟被回拨到 9000：
        // 旧口径 remainingMs(11000, 9000)=2000 会误以为还剩 2 秒且可被继续回拨耗尽；
        // 高水位 10000 时 remaining(11000, 9000, hw=10000)=1000，不因回拨提前也不拉长
        assertEquals(2000L, UnlockThrottle.remainingMs(11000L, 9000L))
        assertEquals(1000L, UnlockThrottle.remainingMs(11000L, 9000L, 10000L))
        // 回拨到到期之后再前进到 11500：已到期为 0
        assertEquals(0L, UnlockThrottle.remainingMs(11000L, 11500L, 10000L))
        // 无历史高水位（0）时与既有二参口径一致（向后兼容）
        assertEquals(500L, UnlockThrottle.remainingMs(1500L, 1000L, 0L))
        assertEquals(500L, UnlockThrottle.remainingMs(1500L, 1000L))
    }

    @Test fun remainingSecondsCeilMatchesWait() {
        // 文案秒数向上取整：0→0、1ms→1、整秒不虚增、59999ms→60 秒（封顶退避 60s 口径）
        assertEquals(0L, UnlockThrottle.remainingSecondsCeil(0L))
        assertEquals(0L, UnlockThrottle.remainingSecondsCeil(-5L))
        assertEquals(1L, UnlockThrottle.remainingSecondsCeil(1L))
        assertEquals(1L, UnlockThrottle.remainingSecondsCeil(1000L))
        assertEquals(2L, UnlockThrottle.remainingSecondsCeil(1001L))
        assertEquals(60L, UnlockThrottle.remainingSecondsCeil(59_999L))
        assertEquals(60L, UnlockThrottle.remainingSecondsCeil(60_000L))
    }

    @Test fun delayScheduleUnchangedByHighWater() {
        // 回归：退避档位与封顶未动（FREE_FAILURES=3 内 0，4 次 1s，5 次 2s，封顶 60s）
        assertEquals(0L, UnlockThrottle.delayAfterFailure(3))
        assertEquals(1000L, UnlockThrottle.delayAfterFailure(4))
        assertEquals(2000L, UnlockThrottle.delayAfterFailure(5))
        assertEquals(60_000L, UnlockThrottle.delayAfterFailure(100))
    }
}
