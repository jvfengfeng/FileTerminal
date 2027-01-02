package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第600批：保险箱媒体库空状态、加载中与加载失败重试界面纯逻辑（手工核算）。
// 1) DialogText.shouldShowRescan600：扫完完整真空也给重新扫描，扫描中仍隐藏与取消扫描分工。
// 2) LoadFeedback.placeholderFailureDescription600：封面占位失败时整句讲解名，加载中回空由界面不设。
// 既有回归：410 取消行与扫描进度行、362 占位状态标签、517 三态空文案不变。
class BmeBatch600MediaEmptyRetryUiTest {

    @Test fun rescan600Gates() {
        // 完整扫完空结果（未取消、非加载）给重新扫描——此前 410 口径仅取消态显，真空无入口
        assertTrue(DialogText.shouldShowRescan600(false, false))
        // 取消后部分结果给重新扫描，与 410 同口径
        assertTrue(DialogText.shouldShowRescan600(true, false))
        // 扫描中不显（见取消扫描钮，不同面重叠）
        assertFalse(DialogText.shouldShowRescan600(false, true))
        assertFalse(DialogText.shouldShowRescan600(true, true))
        // 410 本体不变（仅取消非加载）
        assertFalse(DialogText.shouldShowRescan410(false, false))
        assertTrue(DialogText.shouldShowRescan410(true, false))
        assertEquals("已取消，显示部分结果", DialogText.scanCancelledLine410(true))
        assertEquals("", DialogText.scanCancelledLine410(false))
    }

    @Test fun placeholderFailure600() {
        // 失败回整句，加载中回空（界面不设讲解名，转圈与短名计数不变）
        assertEquals("封面加载失败", LoadFeedback.placeholderFailureDescription600(true))
        assertEquals("", LoadFeedback.placeholderFailureDescription600(false))
        // 362 视觉标签本体不变：失败拼短名加加载失败字样，加载中只短名
        assertEquals("视频 · 加载失败", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_VIDEO, true))
        assertEquals("漫", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_MANGA, false))
        assertEquals("PDF · 加载失败", LoadFeedback.placeholderStateLabel(MediaLibrary.TYPE_PDF, true))
        assertEquals("媒体", LoadFeedback.placeholderStateLabel("其他", false))
    }

    @Test fun regression517_458() {
        // 517 作用域空文案不变
        assertEquals("该作用域还没有条目。先在媒体库添加内容。", DialogText.ungroupedEmptyLine(false, true))
        // 458 扫描进度行不变（扫描中）
        assertEquals("正在查找小说文件… 已扫描 3 个目录，找到 2 项", DialogText.scanProgressLine410("小说", 3, 2))
    }
}
