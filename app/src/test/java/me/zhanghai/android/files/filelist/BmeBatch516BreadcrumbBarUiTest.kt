package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第516批：文件列表面包屑路径栏纯逻辑（手工核算）。
// 1) 段读屏文案：完整原名（不经 373 视觉截断），当前段后拼当前位置，空回空串。
// 2) 滚动目标段钳制：空链回 -1、负钳 0、超尾钳末段、正常原样。
// 既有口径回归：373 长名中段截断与横滑门、260 根名去重与返回上级互斥、348 选目录标题。
class BmeBatch516BreadcrumbBarUiTest {

    @Test fun breadcrumbContentDescriptionFullName() {
        assertEquals("Download", FileListDisplayRules.breadcrumbContentDescription516("Download", false))
        assertEquals("Download（当前位置）", FileListDisplayRules.breadcrumbContentDescription516("Download", true))
        assertEquals("图库（当前位置）", FileListDisplayRules.breadcrumbContentDescription516("  图库  ", true))
        assertEquals("", FileListDisplayRules.breadcrumbContentDescription516(null, true))
        assertEquals("", FileListDisplayRules.breadcrumbContentDescription516("  ", false))
        // 长名读屏回完整原名（26 字），与视觉 373 截断共 24 字不同源但各司其职
        val longName = "abcdefghijklmnopqrstuvwxyz"
        assertEquals(longName, FileListDisplayRules.breadcrumbContentDescription516(longName, false))
        assertEquals(24, FileListDisplayRules.breadcrumbName373(longName).length)
        assertEquals("abcdefghijk…opqrstuvwxyz", FileListDisplayRules.breadcrumbName373(longName))
    }

    @Test fun breadcrumbScrollTargetClamped() {
        assertEquals(2, FileListDisplayRules.breadcrumbScrollTarget516(2, 5))
        assertEquals(0, FileListDisplayRules.breadcrumbScrollTarget516(0, 5))
        assertEquals(4, FileListDisplayRules.breadcrumbScrollTarget516(4, 5))
        assertEquals(4, FileListDisplayRules.breadcrumbScrollTarget516(9, 5))
        assertEquals(0, FileListDisplayRules.breadcrumbScrollTarget516(-3, 5))
        assertEquals(-1, FileListDisplayRules.breadcrumbScrollTarget516(0, 0))
        assertEquals(-1, FileListDisplayRules.breadcrumbScrollTarget516(2, -1))
        assertEquals(0, FileListDisplayRules.breadcrumbScrollTarget516(7, 1))
    }

    @Test fun regression373NeedsScroll() {
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(300, 360))
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(360, 360))
        assertTrue(FileListDisplayRules.breadcrumbNeedsScroll373(361, 360))
        assertTrue(FileListDisplayRules.breadcrumbNeedsScroll373(100, 0))
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(-5, 360))
    }

    @Test fun regression260And348() {
        assertFalse(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("存储", "Download")))
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("Download", "Files")))
        assertFalse(FileListDisplayRules.shouldShowNavigateUpMenuItem(true))
        assertTrue(FileListDisplayRules.shouldShowNavigateUpMenuItem(false))
        assertEquals("Downloads", FileListDisplayRules.pickDirectoryTitleName348("Downloads"))
        assertEquals("abcdefghijk…opqrstuvwxyz", FileListDisplayRules.pickDirectoryTitleName348("abcdefghijklmnopqrstuvwxyz"))
    }
}