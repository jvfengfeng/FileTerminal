package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第513批：保险箱文件列表行纯逻辑（手工核算）。
// 1) 副行三色分档：标签行 primary 档、其余 onSurfaceVariant 档（基础行与备注行同档不抢眼）。
// 2) 主行长名保扩展名截断：与搜索命中行 246 同源 displayHitName，短名原样、长名 28 字保尾。
// 既有口径回归：81 基础副行与标签/备注优先级、197 未知时间门控、234 顶栏常驻标签、
// 246 置顶标记与统计行不报计数、368 多选计数与危险动作、425 标签溢出、501 解锁错误槽。
class BmeBatch513VaultListRowUiTest {

    @Test fun rowLineColorRole513() {
        assertEquals("primary", VaultRowInfo.rowLineColorRole513(true))
        assertEquals("onSurfaceVariant", VaultRowInfo.rowLineColorRole513(false))
        // 基础行与备注行同档：非标签行恒回次要档（界面映射 onSurfaceVariant），不随内容变色
        assertEquals("onSurfaceVariant", VaultRowInfo.rowLineColorRole513(false))
    }

    @Test fun rowDisplayName513MatchesHitName246() {
        assertEquals("a.zip", VaultRowInfo.rowDisplayName513("a.zip"))
        assertEquals("", VaultRowInfo.rowDisplayName513(null))
        assertEquals("", VaultRowInfo.rowDisplayName513(""))
        assertEquals("ok.txt", VaultRowInfo.rowDisplayName513("  ok.txt  "))
        // 恰 28 字原样
        assertEquals("c".repeat(28), VaultRowInfo.rowDisplayName513("c".repeat(28)))
        // 长名保扩展名：28 字、省略号开头、.jpg 结尾（手工复算 246 口径，与命中行逐字一致）
        val long513 = VaultRowInfo.rowDisplayName513("b".repeat(36) + ".jpg")
        assertEquals(28, long513.length)
        assertEquals("…" + "b".repeat(23) + ".jpg", long513)
        assertEquals(VaultSearch.displayHitName("b".repeat(36) + ".jpg"), long513)
        // 无扩展名长名同截断总长
        val noExt513 = VaultRowInfo.rowDisplayName513("a".repeat(40))
        assertEquals(28, noExt513.length)
        assertEquals(VaultSearch.displayHitName("a".repeat(40)), noExt513)
    }

    @Test fun regression81BaseAndSecondary() {
        assertEquals("文件夹 · 3 项", VaultRowInfo.baseLine(true, 3, "", ""))
        assertEquals("文件夹 · 0 项", VaultRowInfo.baseLine(true, -1, "", ""))
        assertEquals("1.0 KB · 2026-01-01", VaultRowInfo.baseLine(false, 0, "1.0 KB", "2026-01-01"))
        assertEquals("1.0 KB", VaultRowInfo.baseLine(false, 0, "1.0 KB", ""))
        assertEquals("", VaultRowInfo.baseLine(false, 0, "", ""))
        assertTrue(VaultRowInfo.hasBaseLine(true, "", ""))
        assertFalse(VaultRowInfo.hasBaseLine(false, "", ""))
        assertTrue(VaultRowInfo.hasBaseLine(false, "1 KB", ""))
        assertEquals("#a #b", VaultRowInfo.secondaryLine425(listOf("a", "b"), "备注x"))
        assertEquals("备注x", VaultRowInfo.secondaryLine425(emptyList(), " 备注x "))
        assertFalse(VaultRowInfo.hasSecondaryLine(emptyList(), "  "))
        assertTrue(VaultRowInfo.hasSecondaryLine(listOf("a"), ""))
    }

    @Test fun regression197And246() {
        // 197：未知时间门控（0 与负与超 9999 年末皆未知、合法已知）
        assertFalse(VaultRowInfo.isKnownRowTime(0L))
        assertFalse(VaultRowInfo.isKnownRowTime(-5L))
        assertTrue(VaultRowInfo.isKnownRowTime(1704067200000L))
        assertFalse(VaultRowInfo.isKnownRowTime(253402300800000L))
        assertTrue(VaultRowInfo.isKnownRowTime(253402300799999L))
        // 246：置顶后缀与统计行不报计数
        assertEquals(" · 已置顶", VaultRowInfo.pinnedSuffix(true))
        assertEquals("", VaultRowInfo.pinnedSuffix(false))
        assertEquals("明文 1.0 KB · 密文 2.0 KB", VaultRowInfo.statsLineWithoutCounts("1.0 KB", "2.0 KB"))
        assertEquals("", VaultRowInfo.statsLineWithoutCounts(null, null))
    }

    @Test fun regression368And425And501() {
        // 234/368：顶栏常驻与多选计数/危险动作
        assertEquals(listOf("移动到…"), VaultRowInfo.selectionResidentLabels())
        assertEquals("已选择 0 项", VaultRowInfo.selectionCountLine368(0))
        assertEquals("已选择 3 项", VaultRowInfo.selectionCountLine368(3))
        assertEquals("已选择 0 项", VaultRowInfo.selectionCountLine368(-2))
        assertFalse(VaultRowInfo.hasDangerousSelectionAction368(0))
        assertTrue(VaultRowInfo.hasDangerousSelectionAction368(2))
        // 425：标签溢出前 3 加共 N 个
        assertEquals("#a #b #c …共4个", VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d")))
        assertEquals("#a #b #c", VaultTags.tagOverflowSummary425(listOf("a", "b", "c")))
        // 501：解锁错误文案直通（trim 判空，不截断权威文案）
        assertEquals("", VaultRowInfo.unlockErrorText333(null))
        assertEquals("暗码不正确", VaultRowInfo.unlockErrorText333("  暗码不正确  "))
        assertFalse(VaultRowInfo.rowDisplayName513("a.zip").contains("…"))
    }
}