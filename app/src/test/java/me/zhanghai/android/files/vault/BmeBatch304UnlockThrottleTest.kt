package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch304UnlockThrottleTest {

    @Test fun nextAllowedReturnsZeroWithoutDelay() {
        // 手工核算：无退避时到期清零，旧到期不保留
        assertEquals(0L, UnlockThrottle.nextAllowedAfterFailure(9999L, 100000L, 0L))
        assertEquals(0L, UnlockThrottle.nextAllowedAfterFailure(9999L, 100000L, -5L))
        assertEquals(0L, UnlockThrottle.nextAllowedAfterFailure(0L, 0L, 0L))
    }

    @Test fun nextAllowedTakesLaterOfCandidateAndPrevious() {
        // 手工核算：candidate=高水位+退避；100000+1000=101000 大于旧 0
        assertEquals(101000L, UnlockThrottle.nextAllowedAfterFailure(0L, 100000L, 1000L))
        // 旧到期 200000 大于 candidate 101000 时保留旧到期，退避不回退
        assertEquals(200000L, UnlockThrottle.nextAllowedAfterFailure(200000L, 100000L, 1000L))
        // 节流文件 nextAllowed 被改小到 90000 时，candidate 100000+2000=102000 兜底不缩短
        assertEquals(102000L, UnlockThrottle.nextAllowedAfterFailure(90000L, 100000L, 2000L))
        // 负旧到期按 0 钳制：candidate 1000+1000=2000
        assertEquals(2000L, UnlockThrottle.nextAllowedAfterFailure(-500L, 1000L, 1000L))
        // 墙钟前跳合法到期：candidate 500000+4000=504000 大于旧 200000
        assertEquals(504000L, UnlockThrottle.nextAllowedAfterFailure(200000L, 500000L, 4000L))
    }

    @Test fun recoveredHighWaterFloorsAtNextAllowedMinusMaxDelay() {
        // MAX_DELAY_MS=60000：floor=200000-60000=140000
        assertEquals(140000L, UnlockThrottle.recoveredHighWaterMs(100000L, 200000L))
        // 合法高水位 150000 已高于 floor，原样保留
        assertEquals(150000L, UnlockThrottle.recoveredHighWaterMs(150000L, 200000L))
        // 高水位恰等于 floor 时不虚抬
        assertEquals(140000L, UnlockThrottle.recoveredHighWaterMs(140000L, 200000L))
    }

    @Test fun recoveredHighWaterHandlesZeroAndNegative() {
        // 无到期时仅钳非负：5000 原样，负数归零
        assertEquals(5000L, UnlockThrottle.recoveredHighWaterMs(5000L, 0L))
        assertEquals(0L, UnlockThrottle.recoveredHighWaterMs(-100L, 0L))
        assertEquals(0L, UnlockThrottle.recoveredHighWaterMs(-100L, -100L))
        // 到期 30000 小于封顶退避，下界为负，不虚抬高水位
        assertEquals(0L, UnlockThrottle.recoveredHighWaterMs(0L, 30000L))
        assertEquals(7000L, UnlockThrottle.recoveredHighWaterMs(7000L, 30000L))
    }

    @Test fun recoveredHighWaterBoundsRollbackRemaining() {
        // 节流文件高水位被改小为 100000、到期 200000：自愈后高水位 140000
        // 墙钟回拨到 100000 时有效时刻取高水位 140000，剩余 200000-140000=60000 不提前到期
        val recovered = UnlockThrottle.recoveredHighWaterMs(100000L, 200000L)
        assertEquals(60000L, UnlockThrottle.remainingMs(200000L, 100000L, recovered))
        // 未自愈时剩余会虚增为 100000，说明必须先经 recovered 口径
        assertEquals(100000L, UnlockThrottle.remainingMs(200000L, 100000L, 100000L))
    }
}
