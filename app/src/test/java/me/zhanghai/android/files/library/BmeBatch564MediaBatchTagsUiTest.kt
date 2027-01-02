
package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第564批：媒体库批量标签编辑界面 UI 复查纯逻辑（手工核算）。
// 1) BatchTags.canBatchTagEdit564：批量标签弹窗添加/移除钮可点门（解析后非空才可点，空操作不再走 Toast 假成功）。
// 2) BatchTags.clampTagInput564：批量标签输入钳长（8×24+7=199，同保险箱377口径）。
// 3) BatchTags.existingTagsContentDescription564：已有标签行完整读屏（规范化全量井号串，区别于341视觉截断）。
// 既有口径回归：13 解析与规范化、289 改名合并、131 批量结果提示、377 保险箱输入钳长与保存门。
class BmeBatch564MediaBatchTagsUiTest {

    @Test fun canBatchTagEdit564Cases() {
        // 空/纯空白/纯分隔符解析后为空不可点（旧口径恒可点走 0 项变更 Toast 并关窗）
        assertEquals(0, BatchTags.parseInput("").size)
        assertEquals(0, BatchTags.parseInput("   ").size)
        assertEquals(0, BatchTags.parseInput("，、,, ").size)
        assertFalse(BatchTags.canBatchTagEdit564(BatchTags.parseInput("").size))
        assertFalse(BatchTags.canBatchTagEdit564(BatchTags.parseInput("，、").size))
        assertFalse(BatchTags.canBatchTagEdit564(0))
        assertFalse(BatchTags.canBatchTagEdit564(-2))
        // 有一标签即可点（添加/移除共用同一输入文本，两钮同门同值）
        assertTrue(BatchTags.canBatchTagEdit564(BatchTags.parseInput("新标签").size))
        assertTrue(BatchTags.canBatchTagEdit564(1))
        assertTrue(BatchTags.canBatchTagEdit564(8))
    }

    @Test fun clampTagInput564Cases() {
        // 上限手工核算：8×24 + 7 个分隔符 = 199（与 VaultTagUi377 的 24*8+7 同值）
        assertEquals(199, BatchTags.MAX_TAG_INPUT_CHARS564)
        assertEquals("", BatchTags.clampTagInput564(null))
        assertEquals("", BatchTags.clampTagInput564(""))
        assertEquals("abc", BatchTags.clampTagInput564("abc"))
        assertEquals(199, BatchTags.clampTagInput564("x".repeat(500)).length)
        // 恰上限原样保留（8 个 24 字标签加 7 分隔符）
        val atLimit = (1..8).joinToString(",") { "t".repeat(24) }
        assertEquals(199, atLimit.length)
        assertEquals(atLimit, BatchTags.clampTagInput564(atLimit))
    }

    @Test fun existingTagsA11y564() {
        // 空回空不渲染；短串与341视觉短串同值；规范化口径同 normalizeAll（小写/去重/全角空白）
        assertEquals("", BatchTags.existingTagsContentDescription564(null))
        assertEquals("", BatchTags.existingTagsContentDescription564(emptyList()))
        assertEquals("#tech #life", BatchTags.existingTagsContentDescription564(listOf("Tech", " life ")))
        assertEquals("#a #b", BatchTags.existingTagsContentDescription564(listOf("A", "b", "A")))
        // 长串：读屏全量不截断（341 视觉截 90 字加"…共 N 个"，读屏回全部 8 个规范化标签井号串）
        val longTags = (1..8).map { "t".repeat(20) + it }
        val desc = BatchTags.existingTagsContentDescription564(longTags)
        assertEquals(longTags.joinToString(" ") { "#" + it }, desc)
        assertFalse(desc.contains("…"))
        // 超 8 个按 normalizeAll 上限钳（与341同源规范化后计数口径不漂移）
        assertEquals(8, BatchTags.existingTagsContentDescription564((1..12).map { "t" + it }).split(" ").size)
    }

    @Test fun regression13_289_131_377() {
        // 13：解析分隔与规范化上限不变（564 只加门与钳长，不触 parseInput/normalize 本体）
        assertEquals(listOf("a", "b", "c", "d"), BatchTags.parseInput("a,b，c、d"))
        assertEquals(listOf("fav", "new"), BatchTags.normalizeAll(listOf(" Fav ", "fav", "NEW", "")))
        assertEquals(24, BatchTags.normalizeOne("x".repeat(40)).length)
        assertEquals(8, BatchTags.normalizeAll((1..20).map { "t$it" }).size)
        // 289：改名合并口径不变
        assertEquals(listOf("tech", "life"), BatchTags.renamed(listOf("Tech", "life"), "Tech", " tech "))
        assertEquals(listOf("a", "b", "c", "NEW".lowercase()).let { listOf("a", "b", "c", "new") }, BatchTags.renamed(listOf("a", "b", "c"), "B", "NEW"))
        // 131：批量结果提示本体不变（空操作经564门后不再到达此处，零变更真实分支仍可达）
        assertEquals("标签：0 项变更（共 3 项）", BatchEditReport.line("标签", 3, 0, 0))
        assertEquals("标签：已更新 2 项", BatchEditReport.line("标签", 3, 2, 0))
        // 377：保险箱侧钳长与无动作保存门同值同源（564 与之对齐而非另起一套阈值）
        assertEquals(199, me.zhanghai.android.files.vault.VaultTagUi377.clampTagInput377("x".repeat(500)).length)
        assertFalse(me.zhanghai.android.files.vault.VaultTagUi377.canSaveBatch377(0, 0, false))
        assertTrue(me.zhanghai.android.files.vault.VaultTagUi377.canSaveBatch377(1, 0, false))
    }
}
