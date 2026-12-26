package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes
import me.zhanghai.android.files.ui.player.VideoLoop
import me.zhanghai.android.files.ui.reader.ParagraphSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch16Test {

    // ---- 任务 1 小说段间距档位钳制纯逻辑 ----
    @Test fun paragraphSpacingRules() {
        assertEquals(ParagraphSpacing.DEFAULT_INDEX, ParagraphSpacing.restoreIndex(99))
        assertEquals(ParagraphSpacing.DEFAULT_INDEX, ParagraphSpacing.restoreIndex(-1))
        assertEquals(4, ParagraphSpacing.dpOf(ParagraphSpacing.DEFAULT_INDEX))
        assertEquals(0, ParagraphSpacing.dpOf(0))
        assertEquals(20, ParagraphSpacing.dpOf(4))
        assertEquals(0, ParagraphSpacing.step(0, -1))
        assertEquals(ParagraphSpacing.LEVELS_DP.size - 1, ParagraphSpacing.step(ParagraphSpacing.LEVELS_DP.size - 1, 1))
        assertEquals(3, ParagraphSpacing.step(1, 2))
        assertEquals(2, ParagraphSpacing.nearestIndex(10))
        assertEquals(0, ParagraphSpacing.nearestIndex(-100))
        assertEquals(4, ParagraphSpacing.nearestIndex(1000))
        assertEquals(8, ParagraphSpacing.clampDp(9))
        assertEquals("默认", ParagraphSpacing.label(ParagraphSpacing.DEFAULT_INDEX))
        assertEquals("紧凑", ParagraphSpacing.label(0))
        // 段落切分与 ParagraphCopy 同口径：空行切分、空正文空列表、单行单段
        assertEquals(listOf("甲", "乙"), ParagraphSpacing.paragraphsOf("甲\n\n乙"))
        assertEquals(listOf("甲乙"), ParagraphSpacing.paragraphsOf("甲乙"))
        assertTrue(ParagraphSpacing.paragraphsOf("").isEmpty())
    }

    // ---- 任务 2 视频单曲循环开关纯逻辑 ----
    @Test fun videoLoopRules() {
        // 无记录默认关；有记录按存量恢复
        assertFalse(VideoLoop.restore(false, true))
        assertFalse(VideoLoop.restore(false, false))
        assertTrue(VideoLoop.restore(true, true))
        assertFalse(VideoLoop.restore(true, false))
        // 切换互翻、往返 label 互异非空、播完重播口径与开关一致
        assertTrue(VideoLoop.next(false))
        assertFalse(VideoLoop.next(true))
        assertEquals("单曲循环", VideoLoop.label(true))
        assertEquals("循环关", VideoLoop.label(false))
        assertTrue(VideoLoop.label(true) != VideoLoop.label(false))
        assertTrue(VideoLoop.shouldReplayOnEnded(true))
        assertFalse(VideoLoop.shouldReplayOnEnded(false))
        assertEquals("__video_loop__", VideoLoop.PREF_KEY)
    }

    // ---- 任务 3 媒体库按类型统计条纯逻辑 ----
    @Test fun byTypeStatsBarRules() {
        fun item(key: String, type: String, read: Boolean? = null, rating: Int = 0, spentMs: Long = 0L) =
            MediaItem(key = key, type = type, title = key, addedAt = 1L, rating = rating, spentMs = spentMs, readOverride = read)
        val entries = listOf(
            MediaEntry(item("f:/v1", MediaTypes.TYPE_VIDEO, read = true, rating = 5, spentMs = 60000), null),
            MediaEntry(item("f:/v2", MediaTypes.TYPE_VIDEO), null),
            MediaEntry(item("f:/n1", MediaTypes.TYPE_NOVEL), null),
            MediaEntry(item("f:/m1", MediaTypes.TYPE_MANGA), null)
        )
        val ov = MediaLibraryOverviewCalc.compute(entries)
        // 恒四类全显（视频/小说/漫画/PDF），顺序与总览 TYPES 一致，0 也显示
        assertEquals("视频 2 · 小说 1 · 漫画 1 · PDF 0", MediaLibraryOverviewCalc.byTypeBarText(ov))
        assertEquals(4, ov.byType.size)
        assertEquals(2, ov.byType[0].total)
        assertEquals(1, ov.byType[0].finished)
        // 空集合：四类皆 0
        assertEquals("视频 0 · 小说 0 · 漫画 0 · PDF 0", MediaLibraryOverviewCalc.byTypeBarText(MediaLibraryOverviewCalc.compute(emptyList())))
        // 短标签回退
        assertEquals("其他", MediaLibraryOverviewCalc.typeShortLabel(""))
        assertEquals("自定义", MediaLibraryOverviewCalc.typeShortLabel("自定义"))
        // 未知类型条目不污染四类计数（compute 总计含它、四类不含，byTypeBar 只显四类）
        val withUnknown = entries + MediaEntry(item("f:/x", "unknownType"), null)
        val bar = MediaLibraryOverviewCalc.byTypeBarText(MediaLibraryOverviewCalc.compute(withUnknown))
        assertFalse(bar.contains("unknownType"))
        assertEquals("视频 2 · 小说 1 · 漫画 1 · PDF 0", bar)
    }
}
