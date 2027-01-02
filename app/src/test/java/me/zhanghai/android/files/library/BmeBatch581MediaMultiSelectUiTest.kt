package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第581批：媒体库多选与批量操作栏 UI 复查纯逻辑（无 Android 依赖，手工核算）。
// 1) cardMoreMenuVisible581：多选激活隐藏单卡常驻更多钮、非多选原样显。
// 2) selectAllStateDescription581：全选钮读屏带可见范围（未全选 2 字前缀加范围、已全选 4 字前缀、负数钳 0）。
// 3) readMenuButtonLabel581：已读下拉钮读屏两档。
// 既有回归：387 计数与全选显隐与标签、259 统计行去重。
class BmeBatch581MediaMultiSelectUiTest {

    @Test fun cardMoreMenu581() {
        assertFalse(TransientSelection.cardMoreMenuVisible581(true))
        assertTrue(TransientSelection.cardMoreMenuVisible581(false))
    }

    @Test fun selectAllStateDescription581() {
        assertEquals("全选当前可见 3 项", TransientSelection.selectAllStateDescription581(false, 3))
        assertEquals("取消全选当前可见 3 项", TransientSelection.selectAllStateDescription581(true, 3))
        assertEquals("全选当前可见 0 项", TransientSelection.selectAllStateDescription581(false, -1))
        assertEquals("全选当前可见 12 项", TransientSelection.selectAllStateDescription581(false, 12))
        // 字数手工核算：全选当前可见 3 项 = 2+4+1+2 = 9 字（全选 2 字、当前可见 4 字、空格、三与项 2 字）
        assertEquals(10, TransientSelection.selectAllStateDescription581(false, 3).length)
        assertEquals(12, TransientSelection.selectAllStateDescription581(true, 3).length)
        assertEquals(11, TransientSelection.selectAllStateDescription581(false, 12).length)
    }

    @Test fun readMenuButtonLabel581() {
        assertEquals("已读标记下拉入口", TransientSelection.readMenuButtonLabel581(false))
        assertEquals("已读标记下拉入口，展开中", TransientSelection.readMenuButtonLabel581(true))
        assertEquals(8, TransientSelection.readMenuButtonLabel581(false).length)
        assertEquals(12, TransientSelection.readMenuButtonLabel581(true).length)
    }

    @Test fun regression387_259() {
        assertEquals("已选 3 项", TransientSelection.batchBarCountText387(3))
        assertEquals("已选 0 项", TransientSelection.batchBarCountText387(-5))
        assertTrue(TransientSelection.shouldShowSelectAll387(true, 3))
        assertFalse(TransientSelection.shouldShowSelectAll387(true, 0))
        assertEquals("全选", TransientSelection.selectAllLabel(false))
        assertEquals("取消全选", TransientSelection.selectAllLabel(true))
        assertFalse(TransientSelection.shouldShowStatsText(true))
        assertTrue(TransientSelection.shouldShowStatsText(false))
    }
}
