package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.ChapterFilter
import me.zhanghai.android.files.ui.player.ResumePrompt
import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.vault.VaultStatsCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch4Test {

    // ---- 任务1 小说目录按章节标题过滤纯逻辑 ----
    private val titles = listOf("第一章 起始", "第二章 风波", "第三章 起始之地", "Chapter 4 Finale", "第四章")

    @Test fun chapterFilterMatchesCaseInsensitiveContains() {
        assertTrue(ChapterFilter.matches("Chapter 4 Finale", "chapter"))
        assertTrue(ChapterFilter.matches("第一章 起始", "起始"))
        assertFalse(ChapterFilter.matches("第二章 风波", "起始"))
        assertTrue(ChapterFilter.matches("anything", "")) // 空关键词不过滤
        assertTrue(ChapterFilter.matches("anything", "   "))
    }

    @Test fun chapterFilterIndicesKeepOrderAndEmptyWhenNoMatch() {
        assertEquals(listOf(0, 1, 2, 3, 4), ChapterFilter.filteredIndices(titles, ""))
        assertEquals(listOf(0, 2), ChapterFilter.filteredIndices(titles, "起始"))
        assertEquals(listOf(3), ChapterFilter.filteredIndices(titles, "CHAPTER"))
        assertTrue(ChapterFilter.filteredIndices(titles, "不存在的词").isEmpty())
        assertEquals(listOf(0, 1, 2, 3, 4), ChapterFilter.filteredIndices(titles, "  ")) // 空白关键词等同不过滤
    }

    // ---- 任务2 视频续播选择判定纯逻辑 ----
    @Test fun resumePromptShouldPromptRules() {
        assertTrue(ResumePrompt.shouldPrompt(60_000L, 600_000L)) // 中段进度提示
        assertFalse(ResumePrompt.shouldPrompt(0L, 600_000L)) // 进度为 0 不提示
        assertFalse(ResumePrompt.shouldPrompt(1000L, 600_000L)) // 恰在下限不提示（<=1s 视为从头）
        assertTrue(ResumePrompt.shouldPrompt(1001L, 600_000L))
        assertFalse(ResumePrompt.shouldPrompt(599_500L, 600_000L)) // 距结尾 500ms < 1s 不提示
        assertFalse(ResumePrompt.shouldPrompt(599_000L, 600_000L)) // 距结尾恰 1s 不提示
        assertTrue(ResumePrompt.shouldPrompt(598_999L, 600_000L)) // 距结尾 >1s 才提示
        assertFalse(ResumePrompt.shouldPrompt(60_000L, 0L)) // 总长未知不提示
        assertFalse(ResumePrompt.shouldPrompt(60_000L, -5L))
    }

    @Test fun resumePromptPositionsClamped() {
        assertEquals(60_000L, ResumePrompt.resumePosition(60_000L, 600_000L))
        assertEquals(599_000L, ResumePrompt.resumePosition(700_000L, 600_000L)) // 第205批：超出/贴近结尾钳到总长-1秒边距（不再恰落总长）
        assertEquals(0L, ResumePrompt.resumePosition(-100L, 600_000L))
        assertEquals(60_000L, ResumePrompt.resumePosition(60_000L, 0L)) // 总长未知保留正值
        assertEquals(0L, ResumePrompt.RESTART_POSITION_MS)
    }

    // ---- 任务3 保险箱容量统计纯逻辑 ----
    private fun node(id: String, parentId: String?, name: String, dir: Boolean = false, size: Long = 0L) =
        VaultNode(id, parentId, name, dir, size, 0L, null)

    @Test fun vaultStatsCountsAndPlaintextSum() {
        val nodes = listOf(
            node("d1", null, "A", dir = true),
            node("d2", "d1", "B", dir = true),
            node("f1", "d1", "a.txt", size = 1000L),
            node("f2", "d2", "b.bin", size = 2500L),
            node("f3", null, "c", size = 0L)
        )
        val s = VaultStatsCalc.compute(nodes, 4200L)
        assertEquals(3, s.fileCount)
        assertEquals(2, s.folderCount)
        assertEquals(3500L, s.plaintextBytes) // 文件夹 size 不计入明文总量
        assertEquals(4200L, s.ciphertextBytes) // 密文口径独立传入
    }

    @Test fun vaultStatsCiphertextLengthsAndNegatives() {
        val lengths = mapOf("f1" to 1050L, "f2" to 2600L, "missing" to 500L)
        assertEquals(4150L, VaultStatsCalc.ciphertextFromLengths(lengths))
        assertEquals(0L, VaultStatsCalc.ciphertextFromLengths(mapOf("x" to -10L)))
        val s = VaultStatsCalc.compute(listOf(node("f1", null, "a", size = -5L)), -100L)
        assertEquals(0L, s.plaintextBytes) // 负 size 钳为 0
        assertEquals(0L, s.ciphertextBytes) // 负密文钳为 0
        val empty = VaultStatsCalc.compute(emptyList())
        assertEquals(0, empty.fileCount); assertEquals(0, empty.folderCount)
    }
}
