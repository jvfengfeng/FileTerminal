package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch402QueueLyricsUiTest {
    @Test fun markerByPlayState() {
        assertEquals("", QueueDrawerUi376.queueCurrentMarker402(false, true))
        assertEquals("", QueueDrawerUi376.queueCurrentMarker402(false, false))
        assertEquals("正在播放 ▶", QueueDrawerUi376.queueCurrentMarker402(true, true))
        assertEquals("当前曲目 ❚❚", QueueDrawerUi376.queueCurrentMarker402(true, false))
        // 第340批回归：旧单参口径不变
        assertEquals("正在播放 ▶", VideoQueue.queueCurrentMarker340(true))
        assertEquals("", VideoQueue.queueCurrentMarker340(false))
    }
    @Test fun rowStateDescription() {
        assertEquals("未选中", QueueDrawerUi376.queueRowStateDescription402(false, true))
        assertEquals("未选中", QueueDrawerUi376.queueRowStateDescription402(false, false))
        assertEquals("已选中，正在播放", QueueDrawerUi376.queueRowStateDescription402(true, true))
        assertEquals("已选中，已暂停", QueueDrawerUi376.queueRowStateDescription402(true, false))
        // 第385批轨道菜单同口径回归
        assertEquals("已选中", MediaTracks.trackMenuStateDescription385(true))
        assertEquals("未选中", MediaTracks.trackMenuStateDescription385(false))
    }
    @Test fun subtitlePaddingWithInset() {
        // 可见非小窗：48+44+8+8+底距24=132；紧凑36底距0=100；隐藏与小窗回零；负行高与负底距钳零=64+0=48+0+8+8=64
        assertEquals(132, PlayerControlLayout.subtitleBottomPaddingDp402(true, false, 44, 24))
        assertEquals(100, PlayerControlLayout.subtitleBottomPaddingDp402(true, false, 36, 0))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp402(false, false, 44, 24))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp402(true, true, 44, 24))
        assertEquals(64, PlayerControlLayout.subtitleBottomPaddingDp402(true, false, -5, -9))
        // 旧三参口径回归：44档=108
        assertEquals(108, PlayerControlLayout.subtitleBottomPaddingDp(true, false, 44))
        assertTrue(PlayerControlLayout.subtitleBottomPaddingDp402(true, false, 44, 24) > PlayerControlLayout.subtitleBottomPaddingDp(true, false, 44))
    }
}
