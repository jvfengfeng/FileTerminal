package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 第192批：亮度恢复与竖滑起点纯逻辑（GestureLevels），口径与播放器接线一致。
 * 无记录恢复跟随系统(-1)，退出回 -1，竖滑起点跟随系统时从默认 0.5 起滑。
 */
class BmeBatch192OrientationTest {

    @Test fun brightnessRestoreNoRecordFollowsSystem() {
        // 手工核算：无记录 -> -1（跟随系统）；有记录 40 -> 0.4，0 -> 钳到 0.01，150 -> 钳到 1.0。
        assertEquals(-1f, GestureLevels.restoreBrightness(-1, false), 0.0001f)
        assertEquals(0.4f, GestureLevels.restoreBrightness(40, true), 0.0001f)
        assertEquals(0.01f, GestureLevels.restoreBrightness(0, true), 0.0001f)
        assertEquals(1f, GestureLevels.restoreBrightness(150, true), 0.0001f)
    }

    @Test fun brightnessExitAndDragStart() {
        // 手工核算：退出永远 -1；竖滑起点已设值取钳制值，跟随系统 -1 与负值回默认 0.5。
        assertEquals(-1f, GestureLevels.exitValue(), 0.0001f)
        assertEquals(0.8f, GestureLevels.dragStartBrightness(0.8f), 0.0001f)
        assertEquals(1f, GestureLevels.dragStartBrightness(2f), 0.0001f)
        assertEquals(0.5f, GestureLevels.dragStartBrightness(-1f), 0.0001f)
        assertEquals(0.5f, GestureLevels.dragStartBrightness(-0.5f), 0.0001f)
    }
}
