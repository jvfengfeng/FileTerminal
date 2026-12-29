package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch234VaultListDedupTest {

    @Test fun matchCountLineSingleRow() {
        // 未截断：计数行即命中数（shown=searchHits.size 与真实命中一致时）
        assertEquals("找到 3 项", VaultSearch.matchCountLine(3, 3))
        assertEquals("找到 0 项", VaultSearch.matchCountLine(0, 0))
        // 恰 200 不截断（MAX_RESULTS 阈值）
        assertEquals("找到 200 项", VaultSearch.matchCountLine(200, 200))
        // 截断：单行合并计数截断与缩小范围提示，不再两行同义重复；shown 钳上限口径由调用方传入列表大小
        assertEquals("找到多于 200 项，仅显示前 200 项；请缩小关键词范围", VaultSearch.matchCountLine(201, 200))
        assertEquals("找到多于 200 项，仅显示前 150 项；请缩小关键词范围", VaultSearch.matchCountLine(250, 150))
        // shown 负数钳 0
        assertEquals("找到 0 项", VaultSearch.matchCountLine(5, -1))
    }

    @Test fun hasBaseLineGateKeepsExistingEmptyRule() {
        // 文件夹恒占副行（子项数由 baseLine 给出）
        assertTrue(VaultRowInfo.hasBaseLine(true, "", ""))
        // 文件大小或时间任一非空占行，皆空不占行（与旧 baseText.isNotEmpty 同口径）
        assertTrue(VaultRowInfo.hasBaseLine(false, "1.2 MB", ""))
        assertTrue(VaultRowInfo.hasBaseLine(false, "", "2026-01-02 03:04"))
        assertTrue(VaultRowInfo.hasBaseLine(false, " 1.2 MB ", " 2026-01-02 "))
        assertFalse(VaultRowInfo.hasBaseLine(false, "", ""))
        assertFalse(VaultRowInfo.hasBaseLine(false, "  ", " "))
    }

    @Test fun truncPredicatesUnchanged() {
        assertFalse(VaultSearch.isTruncated(200))
        assertTrue(VaultSearch.isTruncated(201))
        assertEquals("", VaultSearch.truncatedHint(200))
    }
}
