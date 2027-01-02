package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.library.ErrorMessageRules
import me.zhanghai.android.files.provider.archive.ArchiveLimits
import me.zhanghai.android.files.storage.StorageAccessRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// 第523批：文件列表空文件夹与无权限界面纯逻辑（手工核算）。
// 1) 筛选/隐藏开关变化后空状态刷新门控与文案选路（523）：此前两回调只刷适配器，筛空/关隐藏后无空提示、清筛选后空提示残留。
// 2) 空/错长文案读屏完整原句（523）：布局 320dp 限宽 4 行尾截，读屏回完整原句。
// 既有口径回归：117 空提示三分、306 全隐藏专属、328 空态清副标题、349 长词中段省略、412 重试入口与失败副标题、428 归档空、502 搜索三态、157 受限提示、94 失败分类。
class BmeBatch523EmptyPermissionUiTest {

    @Test fun emptyStateRefreshGate523() {
        // 仅成功态重算（与 156 showEmpty 门控一致）
        assertTrue(FileListDisplayRules.emptyStateNeedsRefresh523(true))
        assertFalse(FileListDisplayRules.emptyStateNeedsRefresh523(false))
        assertTrue(FileListDisplayRules.showEmpty(true, 0))
        assertFalse(FileListDisplayRules.showEmpty(true, 1))
        assertFalse(FileListDisplayRules.showEmpty(false, 0))
        // 显示数钳制（156 同源）：筛后数钳到可见总数内
        assertEquals(0, FileListDisplayRules.displayedCount(3, 0))
        assertEquals(3, FileListDisplayRules.displayedCount(3, 99))
        assertEquals(0, FileListDisplayRules.visibleCount(3, 3, false))
        assertEquals(3, FileListDisplayRules.visibleCount(3, 3, true))
    }

    @Test fun emptyHint523Selection() {
        val archiveEmpty = ArchiveLimits.entryCountLine428(0)
        assertEquals("空压缩包", archiveEmpty)
        // 全隐藏优先（306）
        assertEquals(SearchFilter.hiddenOnlyEmptyHint(), FileListDisplayRules.emptyHint523(false, archiveEmpty, true, false, false, ""))
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", FileListDisplayRules.emptyHint523(true, archiveEmpty, true, false, false, ""))
        // 归档空其次（428）
        assertEquals("空压缩包", FileListDisplayRules.emptyHint523(true, archiveEmpty, false, false, false, ""))
        // 搜索/筛选/真空三分（117/349）委托不变
        assertEquals("没有找到「月报」。换个关键词，或清除搜索查看全部文件。", FileListDisplayRules.emptyHint523(false, archiveEmpty, false, true, false, " 月报 "))
        assertEquals("没有符合筛选条件的文件。调整筛选或清除筛选试试。", FileListDisplayRules.emptyHint523(false, archiveEmpty, false, true, true, ""))
        assertEquals("这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。", FileListDisplayRules.emptyHint523(false, archiveEmpty, false, false, false, ""))
        assertEquals(SearchFilter.emptyHint(true, false, "月报"), FileListDisplayRules.emptyHint523(false, archiveEmpty, false, true, false, "月报"))
    }

    @Test fun emptyStateA11y523() {
        // 空/空白归空串（读屏不念空白）
        assertEquals("", FileListDisplayRules.emptyStateContentDescription523(null))
        assertEquals("", FileListDisplayRules.emptyStateContentDescription523("   "))
        // 短句原样（trim）
        assertEquals("这里还没有文件。", FileListDisplayRules.emptyStateContentDescription523(" 这里还没有文件。 "))
        // 长错误句回完整原句（视觉 320dp×4 行尾截、读屏不丢后半句）
        val longError = ErrorMessageRules.describeFailure("读取列表", null, IOException("Permission denied: /storage/emulated/0/Android/data/com.tencent.mm (EACCES)"))
        assertTrue(longError.contains("没有权限"))
        assertEquals(longError.trim(), FileListDisplayRules.emptyStateContentDescription523(" " + longError + " "))
        assertFalse(FileListDisplayRules.emptyStateContentDescription523(" " + longError + " ").contains("…"))
    }

    @Test fun regression117_306_328_349_412_502() {
        assertEquals("没有找到「报告」。换个关键词，或清除搜索查看全部文件。", SearchFilter.emptyHint(true, false, " 报告 "))
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", SearchFilter.hiddenOnlyEmptyHint())
        // 328：空态显示且非搜索清副标题口径（searched 清空谓词）
        assertTrue(SearchFilter.searchedEmptyShouldClearSubtitle(true, 0, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(false, 0, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(true, 1, true))
        // 349 长词中段省略 24 字
        assertEquals(24, SearchFilter.emptyHintQuery349("x".repeat(25)).length)
        assertEquals("x".repeat(11) + "…" + "x".repeat(12), SearchFilter.emptyHintQuery349("x".repeat(25)))
        // 412 重试仅失败无文件、失败副标题恒隐
        assertTrue(SearchFilter.shouldShowErrorRetry412(true, false))
        assertFalse(SearchFilter.shouldShowErrorRetry412(true, true))
        assertFalse(SearchFilter.shouldShowFailureSubtitle412(true, true))
        assertFalse(SearchFilter.shouldShowFailureSubtitle412(true, false))
        // 502 搜索三态：展开藏副标题、收起搜索中保留、空白改词须退搜索
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(true, true))
        assertTrue(SearchFilter.shouldShowSearchSubtitle502(false, true))
        assertTrue(SearchFilter.blankQueryShouldStopSearching502(true, true))
        assertFalse(SearchFilter.blankQueryShouldStopSearching502(false, true))
    }

    @Test fun regression94_157_noPermission() {
        // 94 分类与失败文案口径不变（无权限走权限类下一步句）
        assertEquals(ErrorMessageRules.Category.PERMISSION, ErrorMessageRules.classify(IOException("Permission denied")))
        assertTrue(ErrorMessageRules.describeFailure("读取列表", null, IOException("Permission denied")).contains("没有权限"))
        assertEquals(60, ErrorMessageRules.MAX_DETAIL_CHARS)
        // 157 受限目录专属提示优先于泛化错误（接线侧 restrictedText ?: describeFailure 不变）
        assertEquals("该目录受系统分区存储限制，只能访问本应用自己的子目录，请用系统文件选择器重新授权或改用其他目录", StorageAccessRules.restrictedHint("/sdcard/Android/data/com.tencent.mm", "com.files.explorer"))
        assertNull(StorageAccessRules.restrictedHint("/sdcard/Android/data/com.files.explorer/files", "com.files.explorer"))
        assertNull(StorageAccessRules.restrictedHint("/sdcard/Download", "com.files.explorer"))
    }
}
