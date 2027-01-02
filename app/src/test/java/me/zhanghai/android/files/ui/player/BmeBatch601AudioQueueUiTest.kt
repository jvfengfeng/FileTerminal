package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

// 第601批：音频播放器播放队列与播放列表界面纯逻辑（手工核算）。
// 1) queueActionContentDescription601：上移/下移/移除钮动作加序号加全名，禁用尾缀原因。
// 2) queueTitleWithCurrent601：标题总数后拼当前集整句（越界钳制与 522 同口径、空队列只回总数句）。
// 既有回归：459 行读屏名、402 状态与标记、447 时长、543 标题与行读屏、522 落点、376 高亮不变。
class BmeBatch601AudioQueueUiTest {

    @Test fun queueAction601() {
        // 启用：动作加序号加全名（与 459 同源）
        assertEquals("上移，第 2 集：a.mp4", QueueDrawerUi376.queueActionContentDescription601("上移", 1, "a.mp4", true, ""))
        assertEquals("下移，第 2 集：a.mp4", QueueDrawerUi376.queueActionContentDescription601("下移", 1, "a.mp4", true, null))
        assertEquals("移除，第 3 集：长标题.mp4", QueueDrawerUi376.queueActionContentDescription601("移除", 2, "长标题.mp4", true, ""))
        // 禁用尾缀原因
        assertEquals("上移，第 1 集：a.mp4（已是第一集）", QueueDrawerUi376.queueActionContentDescription601("上移", 0, "a.mp4", false, "已是第一集"))
        assertEquals("下移，第 3 集：c.mp4（已是最后一集）", QueueDrawerUi376.queueActionContentDescription601("下移", 2, "c.mp4", false, "已是最后一集"))
        assertEquals("移除，第 1 集：a.mp4（队列只有一集，不能移除）", QueueDrawerUi376.queueActionContentDescription601("移除", 0, "a.mp4", false, "队列只有一集，不能移除"))
        // 禁用但原因空白：只回启用句式不带括号
        assertEquals("上移，第 1 集：a.mp4", QueueDrawerUi376.queueActionContentDescription601("上移", 0, "a.mp4", false, "  "))
        // 空名/空动作：序号段兜底，与 459 同口径
        assertEquals("第 2 集", QueueDrawerUi376.queueActionContentDescription601("", 1, "", true, ""))
        assertEquals("移除，第 2 集", QueueDrawerUi376.queueActionContentDescription601(" 移除 ", 1, "  ", true, ""))
    }

    @Test fun queueTitleCurrent601() {
        assertEquals("连播队列（3），当前第 2 集", QueueDrawerUi376.queueTitleWithCurrent601("连播队列", 3, 1))
        assertEquals("选集（12），当前第 1 集", QueueDrawerUi376.queueTitleWithCurrent601("选集", 12, 0))
        // 越界钳制与 522 落点同口径
        assertEquals("选集（12），当前第 12 集", QueueDrawerUi376.queueTitleWithCurrent601("选集", 12, 99))
        assertEquals("选集（12），当前第 1 集", QueueDrawerUi376.queueTitleWithCurrent601("选集", 12, -5))
        // 空队列只回总数句，不拼当前段
        assertEquals("选集（0）", QueueDrawerUi376.queueTitleWithCurrent601("选集", 0, 0))
        assertEquals("连播队列（0）", QueueDrawerUi376.queueTitleWithCurrent601("连播队列", -1, 3))
        // 视觉标题本体仍走 543
        assertEquals("连播队列（3）", QueueDrawerUi376.queueTitle543("连播队列", 3))
    }

    @Test fun regression459_402_447_522() {
        assertEquals("第 3 集：长标题.mp4", QueueDrawerUi376.queueRowAccessibilityLabel459(2, "长标题.mp4"))
        assertEquals("已选中，已暂停", QueueDrawerUi376.queueRowStateDescription402(true, false))
        assertEquals("已暂停 ❚❚", QueueDrawerUi376.queueCurrentMarker402(true, false))
        assertEquals("03:25", QueueDrawerUi376.queueDurationText447(205000L, true))
        assertEquals(2, QueueDrawerUi376.queueScrollTarget522(99, 3))
        assertEquals(-1, QueueDrawerUi376.queueScrollTarget522(0, 0))
    }
}
