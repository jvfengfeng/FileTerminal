package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第354批：RTL 方向图标镜像纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch354RtlMirrorTest {

    @Test fun mirroringNeededByDirection() {
        // LTR 不镜像、RTL 镜像（二值口径，调用方传 LocalLayoutDirection 是否 Rtl）
        assertFalse(DisplayScaleRules.mirroringNeeded354(false))
        assertTrue(DisplayScaleRules.mirroringNeeded354(true))
    }

    @Test fun mirrorScaleXFactors() {
        // 需镜像 scaleX -1 翻转、原样 scaleX 1；与 mirroringNeeded 同源不背离
        assertEquals(1f, DisplayScaleRules.mirrorScaleX354(false), 0.0001f)
        assertEquals(-1f, DisplayScaleRules.mirrorScaleX354(true), 0.0001f)
        assertEquals(DisplayScaleRules.mirroringNeeded354(true), DisplayScaleRules.mirrorScaleX354(true) < 0f)
        assertEquals(DisplayScaleRules.mirroringNeeded354(false), DisplayScaleRules.mirrorScaleX354(false) < 0f)
    }

    @Test fun mirrorDoesNotAffectNonDirectionalScale() {
        // 镜像只翻水平方向：scaleX 绝对值恒 1 不缩放图标大小，负号仅在 RTL 时出现
        assertEquals(1f, kotlin.math.abs(DisplayScaleRules.mirrorScaleX354(true)), 0.0001f)
        assertEquals(1f, kotlin.math.abs(DisplayScaleRules.mirrorScaleX354(false)), 0.0001f)
    }
}
