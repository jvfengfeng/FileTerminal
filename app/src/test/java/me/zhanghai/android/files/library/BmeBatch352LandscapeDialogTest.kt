package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch352LandscapeDialogTest {
    // 第352批：横屏矮高360时期望高420与380与480改走 dialogListMaxHeightDp：屏56%取201钳下限240；高屏800按56%再钳期望，420原样、380原样、480取448
    @Test fun landscapeClampsFixedHeights() {
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(420, 360))
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(380, 360))
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(480, 360))
    }
    @Test fun tallScreenKeepsDesiredCappedByRatio() {
        assertEquals(420, ResponsiveLayout.dialogListMaxHeightDp(420, 800))
        assertEquals(380, ResponsiveLayout.dialogListMaxHeightDp(380, 800))
        assertEquals(448, ResponsiveLayout.dialogListMaxHeightDp(480, 800))
        assertEquals(460, ResponsiveLayout.dialogListMaxHeightDp(460, 900))
    }
    @Test fun unmeasuredFallbackAndFloor() {
        assertEquals(420, ResponsiveLayout.dialogListMaxHeightDp(420, 0))
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(420, 1))
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(1, 360))
    }
}
