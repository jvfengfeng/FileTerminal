package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch376QueueDrawerUiTest {
    @Test fun rowHighlightAlpha() {
        assertEquals(0.14f, QueueDrawerUi376.rowHighlightAlpha376(true), 0f)
        assertEquals(0f, QueueDrawerUi376.rowHighlightAlpha376(false), 0f)
    }
    @Test fun actionTintLogic() {
        assertTrue(QueueDrawerUi376.actionTintIsDark376(false, true))
        assertFalse(QueueDrawerUi376.actionTintIsDark376(true, true))
        assertFalse(QueueDrawerUi376.actionTintIsDark376(false, false))
        assertTrue(QueueDrawerUi376.queueActionUsesOnSurface376(true))
        assertFalse(QueueDrawerUi376.queueActionUsesOnSurface376(false))
    }
    @Test fun emptyLineAndMarkerRegression() {
        assertEquals("队列为空，暂无可管理的视频。", QueueDrawerUi376.emptyLine376(0))
        assertEquals("队列为空，暂无可管理的视频。", QueueDrawerUi376.emptyLine376(-1))
        assertEquals("当前队列只有正在播放的这一集，无法移除或调整顺序。", QueueDrawerUi376.emptyLine376(1))
        assertEquals("", QueueDrawerUi376.emptyLine376(2))
        assertEquals("正在播放 ▶", VideoQueue.queueCurrentMarker340(true))
        assertEquals("", VideoQueue.queueCurrentMarker340(false))
        assertEquals("03:45", VideoQueue.queueRowMetaText340(" 03:45 "))
    }
}
