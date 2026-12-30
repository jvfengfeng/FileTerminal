package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch294ClipboardPasteBoundaryTest {

    @Test fun pasteSummaryCounts() {
        // 手工核算：无缺失返空串；多源缺失汇总入队与总数；计数越界钳制后汇总
        assertEquals("", PastePrecheck.pasteSummaryLine(3, 0, 3))
        assertEquals("已跳过 1 个已失效源，继续粘贴 2 项（共 3 项）", PastePrecheck.pasteSummaryLine(3, 1, 2))
        assertEquals("已跳过 2 个已失效源，继续粘贴 0 项（共 2 项）", PastePrecheck.pasteSummaryLine(2, 2, 0))
        assertEquals("已跳过 2 个已失效源，继续粘贴 2 项（共 2 项）", PastePrecheck.pasteSummaryLine(2, 5, 9))
        assertEquals("", PastePrecheck.pasteSummaryLine(-1, -1, -1))
    }

    @Test fun precheckUnchangedRegression() {
        // 第231批既有口径回归：剪切源缺失仅本地剪切参与，同目录剪切与只读目标判定不变
        assertTrue(PastePrecheck.isStaleCutSource(true, true, false))
        assertFalse(PastePrecheck.isStaleCutSource(false, true, false))
        assertFalse(PastePrecheck.isStaleCutSource(true, false, false))
        assertTrue(PastePrecheck.isCutPasteIntoSameDirectory("/a", true, "/a"))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory("/a", true, "/b"))
        assertTrue(PastePrecheck.isPasteTargetReadOnlyBlocked(true))
        assertFalse(PastePrecheck.isPasteTargetReadOnlyBlocked(false))
    }
}
