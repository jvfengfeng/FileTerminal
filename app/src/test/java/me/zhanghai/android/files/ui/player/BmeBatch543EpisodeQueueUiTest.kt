package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

// 第543批：视频播放器选集/连播队列列表纯逻辑（手工核算）。
// 1) queueRowContentDescription543：459 标签后追加时长段（有时长拼「，时长 X」、空/纯空白回本体、空名只回序号段+时长）。
// 2) queueTitle543：种类+「（N）」整句、负钳零、空种类只回计数段。
// 既有口径回归：376 高亮/空单集文案、402 标记与状态、447 时长与模式菜单、459 行读屏名、522 落点钳制。
class BmeBatch543EpisodeQueueUiTest {

    @Test fun queueRowContentDescription543() {
        // 有时长：本体后拼时长段
        assertEquals(
            "第 3 集：长标题.mp4，时长 03:25",
            QueueDrawerUi376.queueRowContentDescription543(2, "长标题.mp4", "03:25")
        )
        assertEquals(
            "第 3 集：长标题.mp4，时长 1:02:03",
            QueueDrawerUi376.queueRowContentDescription543(2, "长标题.mp4", " 1:02:03 ")
        )
        // 时长空/null/纯空白：回 459 本体，不带分号后缀
        assertEquals(
            "第 3 集：长标题.mp4",
            QueueDrawerUi376.queueRowContentDescription543(2, "长标题.mp4", "")
        )
        assertEquals(
            "第 3 集：长标题.mp4",
            QueueDrawerUi376.queueRowContentDescription543(2, "长标题.mp4", null)
        )
        assertEquals(
            "第 3 集：长标题.mp4",
            QueueDrawerUi376.queueRowContentDescription543(2, "长标题.mp4", "   ")
        )
        // 空名：只回序号段 + 时长尾
        assertEquals(
            "第 1 集，时长 00:05",
            QueueDrawerUi376.queueRowContentDescription543(0, "", "00:05")
        )
        assertEquals("第 1 集", QueueDrawerUi376.queueRowContentDescription543(0, "  ", null))
        // 同名不同时长可区分：只靠尾段分辨
        val short543 = QueueDrawerUi376.queueRowContentDescription543(1, "同名.mp4", "01:00")
        val long543 = QueueDrawerUi376.queueRowContentDescription543(1, "同名.mp4", "02:00")
        assertEquals("第 2 集：同名.mp4，时长 01:00", short543)
        assertEquals("第 2 集：同名.mp4，时长 02:00", long543)
        // 与 447 拼装同源：447 已知时长喂入即逐值一致
        assertEquals(
            "第 1 集：a.mp4，时长 03:25",
            QueueDrawerUi376.queueRowContentDescription543(
                0, "a.mp4",
                QueueDrawerUi376.queueDurationText447(205000L, true)
            )
        )
        assertEquals(
            "第 1 集：a.mp4",
            QueueDrawerUi376.queueRowContentDescription543(
                0, "a.mp4",
                QueueDrawerUi376.queueDurationText447(0L, true)
            )
        )
    }

    @Test fun queueTitle543() {
        // 两面整句手工核算（与界面标题同句）
        assertEquals("选集（12）", QueueDrawerUi376.queueTitle543("选集", 12))
        assertEquals("连播队列（3）", QueueDrawerUi376.queueTitle543("连播队列", 3))
        assertEquals("选集（0）", QueueDrawerUi376.queueTitle543("选集", 0))
        // 负钳零不报负数
        assertEquals("选集（0）", QueueDrawerUi376.queueTitle543("选集", -5))
        // 种类空白/null 只回计数段
        assertEquals("（2）", QueueDrawerUi376.queueTitle543(null, 2))
        assertEquals("（2）", QueueDrawerUi376.queueTitle543("  ", 2))
        assertEquals("选集（1）", QueueDrawerUi376.queueTitle543(" 选集 ", 1))
    }

    @Test fun regression376_402_447_459_522() {
        // 376 高亮与空/单集文案不变
        assertEquals(0.14f, QueueDrawerUi376.rowHighlightAlpha376(true))
        assertEquals(0f, QueueDrawerUi376.rowHighlightAlpha376(false))
        assertEquals("队列为空，暂无可管理的视频。", QueueDrawerUi376.emptyLine376(0))
        assertEquals("当前队列只有正在播放的这一集，无法移除或调整顺序。", QueueDrawerUi376.emptyLine376(1))
        assertEquals("", QueueDrawerUi376.emptyLine376(3))
        // 402 标记与状态不变
        assertEquals("正在播放 ▶", QueueDrawerUi376.queueCurrentMarker402(true, true))
        assertEquals("已暂停 ❚❚", QueueDrawerUi376.queueCurrentMarker402(true, false))
        assertEquals("", QueueDrawerUi376.queueCurrentMarker402(false, true))
        assertEquals("已选中，正在播放", QueueDrawerUi376.queueRowStateDescription402(true, true))
        assertEquals("已选中，已暂停", QueueDrawerUi376.queueRowStateDescription402(true, false))
        assertEquals("未选中", QueueDrawerUi376.queueRowStateDescription402(false, false))
        // 447 时长与模式菜单不变（未知/未同步回空串）
        assertEquals("", QueueDrawerUi376.queueDurationText447(0L, true))
        assertEquals("", QueueDrawerUi376.queueDurationText447(205000L, false))
        assertEquals("03:25", QueueDrawerUi376.queueDurationText447(205000L, true))
        assertEquals("1:02:03", QueueDrawerUi376.queueDurationText447(3723000L, true))
        assertEquals("已选中", QueueDrawerUi376.modeMenuState447(true))
        assertEquals("循环  ✓", QueueDrawerUi376.modeMenuText447("循环", true))
        // 459 本体不变（543 空时长回其本体）
        assertEquals("第 3 集：长标题.mp4", QueueDrawerUi376.queueRowAccessibilityLabel459(2, "长标题.mp4"))
        assertEquals("第 1 集", QueueDrawerUi376.queueRowAccessibilityLabel459(0, ""))
        // 522 打开落点钳制不变
        assertEquals(2, QueueDrawerUi376.queueScrollTarget522(2, 10))
        assertEquals(0, QueueDrawerUi376.queueScrollTarget522(-4, 10))
        assertEquals(9, QueueDrawerUi376.queueScrollTarget522(99, 10))
        assertEquals(-1, QueueDrawerUi376.queueScrollTarget522(0, 0))
    }
}
