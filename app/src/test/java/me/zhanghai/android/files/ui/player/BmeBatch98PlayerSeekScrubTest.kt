package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 第 98 批：播放器横滑进度增量与竖滑增量纯逻辑（PlayerSeekScrub），口径与改前内联式一致。
 * 满屏横滑 = 120_000ms；目标钳到 [0,total]；满屏竖滑 = 1.5 倍档位（上滑增大）。
 */
class BmeBatch98PlayerSeekScrubTest {

    @Test fun deltaMsFullWidth120Seconds() {
        // 手工核算：width=1000，acc=250 -> 250/1000*120000 = 30000；acc=-250 -> -30000；acc=0 -> 0。
        assertEquals(30000L, PlayerSeekScrub.deltaMs(250f, 1000))
        assertEquals(-30000L, PlayerSeekScrub.deltaMs(-250f, 1000))
        assertEquals(0L, PlayerSeekScrub.deltaMs(0f, 1000))
        // 满屏：acc=1000 -> 120000。width<=0 或非有限 -> 0。
        assertEquals(120000L, PlayerSeekScrub.deltaMs(1000f, 1000))
        assertEquals(0L, PlayerSeekScrub.deltaMs(250f, 0))
        assertEquals(0L, PlayerSeekScrub.deltaMs(Float.NaN, 1000))
    }

    @Test fun targetMsClampedToRange() {
        // 手工核算：start=50000，total=120000，width=1000。
        // acc=250 -> +30000 -> 80000；acc=-250 -> 20000；
        // acc=5000 -> +600000 -> 650000 钳到 120000；acc=-5000 -> -600000 -> -550000 钳到 0。
        assertEquals(80000L, PlayerSeekScrub.targetMs(50000L, 250f, 1000, 120000L))
        assertEquals(20000L, PlayerSeekScrub.targetMs(50000L, -250f, 1000, 120000L))
        assertEquals(120000L, PlayerSeekScrub.targetMs(50000L, 5000f, 1000, 120000L))
        assertEquals(0L, PlayerSeekScrub.targetMs(50000L, -5000f, 1000, 120000L))
        // total<=0（时长未知）-> 钳到 0（不产生负位置与越界）。
        assertEquals(0L, PlayerSeekScrub.targetMs(50000L, 250f, 1000, 0L))
        // start<0 视为 0：acc=250 -> 0+30000=30000。
        assertEquals(30000L, PlayerSeekScrub.targetMs(-100L, 250f, 1000, 120000L))
    }

    @Test fun verticalDeltaUpIncreases() {
        // 手工核算：height=1000，drag=-100（上滑）-> -(-100)/1000*1.5 = +0.15；
        // drag=+100（下滑）-> -0.15；drag=0 -> 0；height<=0 -> 0。
        assertEquals(0.15f, PlayerSeekScrub.verticalDelta(-100f, 1000), 0.0001f)
        assertEquals(-0.15f, PlayerSeekScrub.verticalDelta(100f, 1000), 0.0001f)
        assertEquals(0f, PlayerSeekScrub.verticalDelta(0f, 1000), 0.0001f)
        assertEquals(0f, PlayerSeekScrub.verticalDelta(-100f, 0), 0.0001f)
        assertEquals(0f, PlayerSeekScrub.verticalDelta(Float.NaN, 1000), 0.0001f)
    }

    @Test fun verticalDeltaFeedsGestureLevelsClamp() {
        // 手工核算：音量 0.7 + 上滑一格(+0.15) = 0.85；亮度 0.05 + 下滑(-0.15) = -0.10 钳到 0.01。
        val up = PlayerSeekScrub.verticalDelta(-100f, 1000)
        assertEquals(0.85f, GestureLevels.afterDrag(0.7f, up, false), 0.0001f)
        val down = PlayerSeekScrub.verticalDelta(100f, 1000)
        assertEquals(0.01f, GestureLevels.afterDrag(0.05f, down, true), 0.0001f)
        // 音量钳制下限 0：0.05 + (-0.15) = -0.10 -> 0.0。
        assertEquals(0.0f, GestureLevels.afterDrag(0.05f, down, false), 0.0001f)
    }
}
