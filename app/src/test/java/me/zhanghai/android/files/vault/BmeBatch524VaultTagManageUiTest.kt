package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第524批：保险箱标签管理界面纯逻辑（手工核算）。
// 1) 单条保存可用性：与批量 377 同源，新旧标签/备注规范化后不等才可保存（无变化恒禁用，不再假报无变化）。
// 2) 单条弹窗文件名回显：视觉 513 保扩展名 28 字、读屏完整原名，与行主行同源。
// 既有口径回归：377 输入钳制与批量门、341 并集溢出行、425 行溢出与副行选路、513 主行截断与分档、73 解析规范化。
class BmeBatch524VaultTagManageUiTest {

    @Test fun canSaveSingle524Gate() {
        // 无变化：标签集合与备注逐字同（规范化后）恒假
        assertFalse(VaultTagUi377.canSaveSingle524(listOf("scifi"), listOf("scifi"), "注", "注"))
        assertFalse(VaultTagUi377.canSaveSingle524(null, null, null, null))
        assertFalse(VaultTagUi377.canSaveSingle524(emptyList(), emptyList(), "", "  "))
        // 仅大小写/空白差异规范化后同值仍假（与写入侧 normalizeAll 同判）
        assertFalse(VaultTagUi377.canSaveSingle524(listOf(" SciFi "), listOf("scifi"), "  a  ", "a"))
        // 标签变化真
        assertTrue(VaultTagUi377.canSaveSingle524(listOf("a"), listOf("a", "b"), "", ""))
        assertTrue(VaultTagUi377.canSaveSingle524(listOf("a"), emptyList(), null, null))
        // 仅备注变化真
        assertTrue(VaultTagUi377.canSaveSingle524(listOf("a"), listOf("a"), "旧", "新"))
        assertTrue(VaultTagUi377.canSaveSingle524(null, null, "", "新备注"))
        // 与写入侧比对同源：377 replacement 口径下无变化与界面禁用同判
        assertEquals(VaultTagUi377.replacementTags377(VaultTags.parseInput("SciFi  novel")), listOf("scifi", "novel"))
        assertFalse(VaultTagUi377.canSaveSingle524(listOf("scifi", "novel"), VaultTagUi377.replacementTags377(VaultTags.parseInput("scifi novel")), "", ""))
    }

    @Test fun singleEditName524() {
        // 短名两口径一致原样
        assertEquals("a.zip", VaultTagUi377.singleEditName524("a.zip"))
        assertEquals("a.zip", VaultTagUi377.singleEditNameContentDescription524("a.zip"))
        assertEquals("ok.txt", VaultTagUi377.singleEditName524("  ok.txt  "))
        assertEquals("ok.txt", VaultTagUi377.singleEditNameContentDescription524("  ok.txt  "))
        // 长名：视觉保扩展名 28 字（…+23字+.jpg）与 513 同源，读屏回完整原名
        val longName = "b".repeat(36) + ".jpg"
        assertEquals(40, longName.length)
        assertEquals("…" + "b".repeat(23) + ".jpg", VaultTagUi377.singleEditName524(longName))
        assertEquals(28, VaultTagUi377.singleEditName524(longName).length)
        assertEquals(VaultRowInfo.rowDisplayName513(longName), VaultTagUi377.singleEditName524(longName))
        assertEquals(longName, VaultTagUi377.singleEditNameContentDescription524(longName))
        // 空回空串
        assertEquals("", VaultTagUi377.singleEditName524(null))
        assertEquals("", VaultTagUi377.singleEditNameContentDescription524(null))
        assertEquals("", VaultTagUi377.singleEditNameContentDescription524("   "))
    }

    @Test fun regression377_341_425_513() {
        // 377 输入钳制 199 与批量门
        assertEquals(199, VaultTagUi377.clampTagInput377("a".repeat(250)).length)
        assertEquals(199, VaultTagUi377.clampRemoveInput377("b".repeat(300)).length)
        assertFalse(VaultTagUi377.canSaveBatch377(0, 0, false))
        assertTrue(VaultTagUi377.canSaveBatch377(0, 0, true))
        assertEquals("编辑标签/备注", VaultTagUi377.singleEditTitle377())
        // 341 并集行与 425 溢出
        assertEquals("#one #two", VaultTags.commonTagsText341(listOf("one", "two")))
        assertEquals("#a #b #c …共4个", VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d")))
        assertEquals("#a #b", VaultRowInfo.secondaryLine425(listOf("a", "b"), "备注x"))
        // 513 分档与主行截断
        assertEquals("primary", VaultRowInfo.rowLineColorRole513(true))
        assertEquals("onSurfaceVariant", VaultRowInfo.rowLineColorRole513(false))
        assertEquals("a.zip", VaultRowInfo.rowDisplayName513("a.zip"))
        assertFalse(VaultRowInfo.rowDisplayName513("a.zip").contains("…"))
    }
}
