package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch463VaultSpaceVerifyUiTest {

    @Test fun verifyProgressLine463() {
        assertEquals("已校验 3/10 · a.txt", VaultIntegrity.verifyProgressLine463(VaultVerifyProgress(3, 10, "a.txt")))
        assertEquals("已校验 0/0 · …", VaultIntegrity.verifyProgressLine463(VaultVerifyProgress(0, 0, "")))
        assertEquals("已校验 10/10 · long-name-with-many-chars.bin", VaultIntegrity.verifyProgressLine463(VaultVerifyProgress(10, 10, "long-name-with-many-chars.bin")))
    }

    @Test fun cancelledSummary463() {
        assertEquals("已取消：检了 2/10", VaultIntegrity.cancelledSummary463(2, 10, 0))
        assertEquals("已取消：检了 2/10 · 发现 3 个问题", VaultIntegrity.cancelledSummary463(2, 10, 3))
        assertEquals("已取消：检了 5/300 · 发现 250 个问题", VaultIntegrity.cancelledSummary463(5, 300, 250))
        assertEquals("已取消：检了 0/0", VaultIntegrity.cancelledSummary463(0, 0, -1))
    }

    @Test fun emptySpaceText463() {
        assertEquals("保险箱是空的。", VaultSpaceAnalysis.emptySpaceText463(0, 0, 0))
        assertEquals("保险箱里只有文件夹，还没有文件。", VaultSpaceAnalysis.emptySpaceText463(0, 0, 3))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(1, 0, 0))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(0, 2, 0))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(1, 0, 3))
    }

    @Test fun existingSummaryRegression463() {
        val rep = VaultSpaceAnalysis.Report(100L, 90L, 10L, 3, 2, 1, emptyList(), emptyList())
        assertEquals("共 3 个文件 · 2 个文件夹 · 回收站 1 个文件", VaultSpaceAnalysis.summaryLine(rep))
        assertEquals("共 3 个文件 · 2 个文件夹", VaultSpaceAnalysis.summaryLineWithoutTrash(rep))
        assertEquals("全部完好：已校验 5 个文件，未发现问题", VaultIntegrity.completeSummary(5))
        assertEquals("· x.bin：加密数据缺失", VaultIntegrity.issueLine(VaultIntegrity.Issue("x.bin", VaultIntegrity.Kind.BLOB_MISSING)))
    }
}
