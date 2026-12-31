package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch373BreadcrumbOverflowUiTest {

    @Test fun longNameMiddleTruncate() {
        assertEquals("Download", FileListDisplayRules.breadcrumbName373("Download"))
        assertEquals("", FileListDisplayRules.breadcrumbName373("  "))
        assertEquals("", FileListDisplayRules.breadcrumbName373(null))
        assertEquals("abcdefghijklmnopqrstuvwx", FileListDisplayRules.breadcrumbName373("abcdefghijklmnopqrstuvwx"))
        assertEquals("abcdefghijk…opqrstuvwxyz", FileListDisplayRules.breadcrumbName373("abcdefghijklmnopqrstuvwxyz"))
        assertEquals(24, FileListDisplayRules.breadcrumbName373("abcdefghijklmnopqrstuvwxyz").length)
    }

    @Test fun needsScrollGate() {
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(300, 360))
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(360, 360))
        assertTrue(FileListDisplayRules.breadcrumbNeedsScroll373(361, 360))
        assertTrue(FileListDisplayRules.breadcrumbNeedsScroll373(800, 360))
        assertTrue(FileListDisplayRules.breadcrumbNeedsScroll373(100, 0))
        assertFalse(FileListDisplayRules.breadcrumbNeedsScroll373(-5, 360))
    }

    @Test fun dedupRegression() {
        assertFalse(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("存储", "Download")))
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("Download", "Files")))
        assertFalse(FileListDisplayRules.shouldShowNavigateUpMenuItem(true))
        assertTrue(FileListDisplayRules.shouldShowNavigateUpMenuItem(false))
    }

    @Test fun pickTitleRegression() {
        assertEquals("Downloads", FileListDisplayRules.pickDirectoryTitleName348("Downloads"))
        assertEquals("abcdefghijk…opqrstuvwxyz", FileListDisplayRules.pickDirectoryTitleName348("abcdefghijklmnopqrstuvwxyz"))
    }
}
