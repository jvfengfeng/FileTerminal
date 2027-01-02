package me.zhanghai.android.files.ui.player

import me.zhanghai.android.files.reader.ChapterProgress
import me.zhanghai.android.files.ui.reader.ReaderPageLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第522批：音频播放器播放列表纯逻辑（手工核算）。
// 1) 打开滚动落点：队列/选集两列表打开定位当前曲（钳制、空表回 -1 跳过），与目录 520 同钳制口径。
// 2) 选集字号步进钮：端点禁用与读屏走 519 同源复用（总量 EpisodeFontSize.LABELS=3）。
// 既有口径回归：376 高亮与单集文案、402 标记与读屏态、447 时长与模式菜单、459 行读屏名、497 随机下一首、242 顶栏队列去重。
class BmeBatch522AudioPlaylistUiTest {

    @Test fun queueScrollTarget522() {
        // 正常：当前下标即落点
        assertEquals(2, QueueDrawerUi376.queueScrollTarget522(2, 10))
        assertEquals(0, QueueDrawerUi376.queueScrollTarget522(0, 3))
        assertEquals(9, QueueDrawerUi376.queueScrollTarget522(9, 10))
        // 越界钳端：负回首、超尾回末
        assertEquals(0, QueueDrawerUi376.queueScrollTarget522(-4, 10))
        assertEquals(9, QueueDrawerUi376.queueScrollTarget522(99, 10))
        assertEquals(0, QueueDrawerUi376.queueScrollTarget522(5, 1))
        // 空/非法队列：回 -1 跳过滚动
        assertEquals(-1, QueueDrawerUi376.queueScrollTarget522(0, 0))
        assertEquals(-1, QueueDrawerUi376.queueScrollTarget522(3, -2))
    }

    @Test fun episodeFontStep519Reuse() {
        // 选集字号三档真实总数
        assertEquals(3, EpisodeFontSize.LABELS.size)
        // 首档减小端、末档增大端、中间两端皆假
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, EpisodeFontSize.LABELS.size))
        assertFalse(ReaderPageLine.mangaStepIsMax519(0, EpisodeFontSize.LABELS.size))
        assertTrue(ReaderPageLine.mangaStepIsMax519(2, EpisodeFontSize.LABELS.size))
        assertFalse(ReaderPageLine.mangaStepIsMin519(1, EpisodeFontSize.LABELS.size))
        assertFalse(ReaderPageLine.mangaStepIsMax519(1, EpisodeFontSize.LABELS.size))
        // 读屏：行标签+增大/减小+当前档名+端点后缀
        assertEquals("选集字号增大，当前选集大（已是最大）", ReaderPageLine.mangaStepButtonLabel519("选集字号", 1, EpisodeFontSize.label(2), false, true))
        assertEquals("选集字号减小，当前选集小（已是最小）", ReaderPageLine.mangaStepButtonLabel519("选集字号", -1, EpisodeFontSize.label(0), true, false))
        assertEquals("选集字号增大，当前选集中", ReaderPageLine.mangaStepButtonLabel519("选集字号", 1, EpisodeFontSize.label(1), false, false))
    }

    @Test fun regression376_402_447_459_497_242() {
        // 376 高亮与空/单集文案
        assertEquals(0.14f, QueueDrawerUi376.rowHighlightAlpha376(true))
        assertEquals(0f, QueueDrawerUi376.rowHighlightAlpha376(false))
        assertEquals("队列为空，暂无可管理的视频。", QueueDrawerUi376.emptyLine376(0))
        // 402 当前标记与读屏态
        assertEquals("正在播放 ▶", QueueDrawerUi376.queueCurrentMarker402(true, true))
        assertEquals("已暂停 ❚❚", QueueDrawerUi376.queueCurrentMarker402(true, false))
        assertEquals("已选中，已暂停", QueueDrawerUi376.queueRowStateDescription402(true, false))
        assertEquals("未选中", QueueDrawerUi376.queueRowStateDescription402(false, true))
        // 447 时长副行（未知不冒充零）与模式菜单勾
        assertEquals("", QueueDrawerUi376.queueDurationText447(0L, true))
        assertEquals("03:25", QueueDrawerUi376.queueDurationText447(205000L, true))
        assertEquals("循环  ✓", QueueDrawerUi376.modeMenuText447("循环", true))
        // 459 行读屏名（序号+全名）
        assertEquals("第 3 集：长标题.mp4", QueueDrawerUi376.queueRowAccessibilityLabel459(2, "长标题.mp4"))
        assertEquals("第 1 集", QueueDrawerUi376.queueRowAccessibilityLabel459(0, ""))
        // 497 随机下一首不重复当前（种子 0 选候选首项）
        assertEquals(0, VideoQueue.shuffledNextIndex(2, 5, 0L))
        assertEquals(3, VideoQueue.shuffledNextIndex(2, 5, 2L))
        // 242 顶栏队列按钮去重
        assertEquals("队列", VideoQueue.topBarQueueButtonText(5))
        assertEquals("队列（空）", VideoQueue.topBarQueueButtonText(0))
        // 520 目录落点同钳制口径回归（无筛选位置即章号）
        assertEquals(2, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 1, 2, 3), 2, 4))
    }
}
