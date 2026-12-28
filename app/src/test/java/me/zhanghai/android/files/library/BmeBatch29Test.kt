package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.RemainingTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch29Test {

    // ---- 任务 1 小说书签备注（规范化/截断/变更判定、保险箱密文口径、withNote） ----
    @Test fun novelBookmarkNoteRules() {
        assertTrue(NovelBookmarkNote.canEdit("f:/sdcard/a.txt"))
        assertTrue(NovelBookmarkNote.canEdit("v:node1"))
        assertTrue(NovelBookmarkNote.usesEncryptedStorage("v:x"))
        assertFalse(NovelBookmarkNote.usesEncryptedStorage("f:/x"))
        assertTrue(NovelBookmarkNote.isVaultKey("v:x"))
        assertFalse(NovelBookmarkNote.isVaultKey("f:/x"))
        assertEquals("", NovelBookmarkNote.normalize(null))
        assertEquals("", NovelBookmarkNote.normalize("   "))
        assertEquals("hi", NovelBookmarkNote.normalize("  hi  "))
        assertEquals("a".repeat(200), NovelBookmarkNote.normalize("a".repeat(300)))
        assertTrue(NovelBookmarkNote.isClear(""))
        assertTrue(NovelBookmarkNote.isClear(null))
        assertFalse(NovelBookmarkNote.isClear("x"))
        assertFalse(NovelBookmarkNote.wouldChange("a".repeat(200), "a".repeat(300)))
        assertTrue(NovelBookmarkNote.wouldChange("a".repeat(200), "b"))
        assertFalse(NovelBookmarkNote.wouldChange(" hi ", "hi"))
        assertTrue(NovelBookmarkNote.wouldChange("hi", ""))
        assertFalse(NovelBookmarkNote.wouldChange("", "  "))
        assertEquals("", NovelBookmarkNote.summary(""))
        assertEquals("hi", NovelBookmarkNote.summary("hi"))
        assertEquals("a".repeat(40) + "\u2026", NovelBookmarkNote.summary("a".repeat(50)))
        val a = NovelBookmark(chapterIndex = 2, scrollFraction = 0.5f, paragraphIndex = 3, createdAt = 2L, excerpt = "摘")
        val b = NovelBookmark(chapterIndex = 1, scrollFraction = 0.1f, paragraphIndex = -1, createdAt = 1L)
        val list = listOf(b, a)
        val noted = NovelBookmarks.withNote(list, a, "  泪点  ")
        assertEquals("泪点", noted[1].note)
        assertEquals("2:3", noted[1].positionKey)
        assertEquals("摘", noted[1].excerpt)
        assertEquals("", noted[0].note)
        assertEquals(200, NovelBookmarks.withNote(list, b, "x".repeat(300))[0].note.length)
        assertEquals("", NovelBookmarks.withNote(noted, a, "   ")[1].note)
        val missing = NovelBookmark(chapterIndex = 9, paragraphIndex = 0)
        assertEquals(list, NovelBookmarks.withNote(list, missing, "x"))
    }

    // ---- 任务 2 视频剩余时长（剩余/倍速换算/格式化/边界钳制） ----
    @Test fun remainingTimeRules() {
        assertEquals(1.0f, RemainingTime.effectiveSpeed(1.0f))
        assertEquals(2.0f, RemainingTime.effectiveSpeed(2.0f))
        assertEquals(1.0f, RemainingTime.effectiveSpeed(0f))
        assertEquals(1.0f, RemainingTime.effectiveSpeed(-1f))
        assertEquals(1.0f, RemainingTime.effectiveSpeed(Float.NaN))
        assertEquals(1.0f, RemainingTime.effectiveSpeed(Float.POSITIVE_INFINITY))
        // 剩余原始毫秒：total-position，位置钳到 0..total，总时长≤0 为 0
        assertEquals(60000L, RemainingTime.remainingMs(60000L, 120000L))
        assertEquals(0L, RemainingTime.remainingMs(120000L, 120000L))
        assertEquals(120000L, RemainingTime.remainingMs(0L, 120000L))
        assertEquals(120000L, RemainingTime.remainingMs(-5000L, 120000L))
        assertEquals(0L, RemainingTime.remainingMs(999999L, 120000L))
        assertEquals(0L, RemainingTime.remainingMs(1000L, 0L))
        assertEquals(0L, RemainingTime.remainingMs(1000L, -5L))
        // 倍速换算：2x 剩余减半、0.5x 剩余翻倍、1x 原样；手算四舍五入
        assertEquals(30000L, RemainingTime.remainingAtSpeedMs(60000L, 120000L, 2.0f))
        assertEquals(120000L, RemainingTime.remainingAtSpeedMs(60000L, 120000L, 0.5f))
        assertEquals(60000L, RemainingTime.remainingAtSpeedMs(60000L, 120000L, 1.0f))
        // 剩余 59000ms /2 = 29500ms
        assertEquals(29500L, RemainingTime.remainingAtSpeedMs(61000L, 120000L, 2.0f))
        // 剩余 60001ms /1 = 60001ms
        assertEquals(60001L, RemainingTime.remainingAtSpeedMs(59999L, 120000L, 1.0f))
        // 非法倍速回退 1.0
        assertEquals(60000L, RemainingTime.remainingAtSpeedMs(60000L, 120000L, 0f))
        assertEquals(60000L, RemainingTime.remainingAtSpeedMs(60000L, 120000L, Float.NaN))
        // 格式化：截断到秒；<1小时 MM:SS，≥1小时 H:MM:SS；负值按 0
        assertEquals("00:00", RemainingTime.format(0L))
        assertEquals("00:00", RemainingTime.format(-1000L))
        assertEquals("01:00", RemainingTime.format(60000L))
        assertEquals("01:30", RemainingTime.format(90500L))
        assertEquals("59:59", RemainingTime.format(3599999L))
        assertEquals("1:00:00", RemainingTime.format(3600000L))
        assertEquals("1:01:01", RemainingTime.format(3661000L))
        assertEquals("2:00:00", RemainingTime.format(7200000L))
        // 剩余文案：带「-」前缀；无总时长空串
        assertEquals("剩余 -01:00", RemainingTime.remainingLine(60000L, 120000L, 1.0f))
        assertEquals("剩余 -00:30", RemainingTime.remainingLine(60000L, 120000L, 2.0f))
        assertEquals("剩余 -00:29", RemainingTime.remainingLine(61000L, 120000L, 2.0f))
        assertEquals("剩余 -00:00", RemainingTime.remainingLine(120000L, 120000L, 1.0f))
        assertEquals("", RemainingTime.remainingLine(0L, 0L, 1.0f))
        assertEquals("", RemainingTime.remainingLine(1000L, -5L, 1.0f))
        // 控制条总文案：已播/总时长 · 剩余；无总时长只显示已播/总时长
        assertEquals("01:00 / 02:00 · 剩余 -01:00", RemainingTime.controlLine(60000L, 120000L, 1.0f))
        assertEquals("01:00 / 02:00 · 剩余 -00:30", RemainingTime.controlLine(60000L, 120000L, 2.0f))
        assertEquals("00:00 / 00:00", RemainingTime.controlLine(0L, 0L, 1.0f))
        // 1小时以上总时长：0位置/1:01:01总时长，1x 剩余同总时长。手算口径：format()<1h 为 %02d:%02d，0 秒=>"00:00"（与上面 format(0) 同口径），≥1h 总时长为 1:01:01
        assertEquals("00:00 / 1:01:01 · 剩余 -1:01:01", RemainingTime.controlLine(0L, 3661000L, 1.0f))
    }

    // ---- 任务 3 类型完成率统计（百分比/空类型/作用域隔离/文案） ----
    private fun entry(key: String, type: String = "novel", progress: MediaProgress? = null, readOverride: Boolean? = null): MediaEntry =
        MediaEntry(MediaItem(key = key, type = type, title = "t", addedAt = 1L, readOverride = readOverride), progress)

    private fun prog(key: String, value: Long, total: Long): MediaProgress =
        MediaProgress(key = key, type = "novel", title = "t", value = value, extra = null, total = total, updatedAt = 1L)

    private fun statsOf(total: Int, finished: Int): MediaTypeStats =
        MediaTypeStats(type = "novel", total = total, finished = finished, spentMs = 0L, avgRating = 0.0, ratedCount = 0)

    @Test fun typeCompletionRules() {
        assertEquals(0, TypeCompletion.percentOf(0, 0))
        assertEquals(0, TypeCompletion.percentOf(-1, 0))
        assertEquals(0, TypeCompletion.percentOf(4, 0))
        assertEquals(25, TypeCompletion.percentOf(4, 1))
        assertEquals(33, TypeCompletion.percentOf(3, 1))
        // 第 172 批：完成率四舍五入口径统一（2/3=67，与进度百分比一致；旧向下取整 66 已废弃）
        assertEquals(67, TypeCompletion.percentOf(3, 2))
        assertEquals(100, TypeCompletion.percentOf(2, 2))
        // finished 超总数钳到总数
        assertEquals(100, TypeCompletion.percentOf(2, 99))
        assertEquals(0, TypeCompletion.percentOf(2, -1))
        assertEquals(25, TypeCompletion.percentOf(statsOf(4, 1)))
        assertEquals(0, TypeCompletion.percentOf(statsOf(0, 0)))
        // 文案：空类型空串不附徽标；有条目「· 完成率 N%」
        assertEquals("", TypeCompletion.lineOf(statsOf(0, 0)))
        assertEquals("", TypeCompletion.lineOf(0, 0))
        assertEquals(" · 完成率 25%", TypeCompletion.lineOf(statsOf(4, 1)))
        assertEquals(" · 完成率 0%", TypeCompletion.lineOf(statsOf(4, 0)))
        assertEquals(" · 完成率 100%", TypeCompletion.lineOf(2, 2))
        // 条目口径：手动标记优先（readOverride=true 无进度也算已读完）
        val entries = listOf(
            entry("f:/a", progress = prog("f:/a", 10L, 10L)),
            entry("f:/b", readOverride = true),
            entry("f:/c", readOverride = false, progress = prog("f:/c", 10L, 10L)),
            entry("f:/d", progress = prog("f:/d", 5L, 10L))
        )
        assertEquals(50, TypeCompletion.percentOfType(entries, "novel"))
        assertEquals(0, TypeCompletion.percentOfType(entries, "video"))
        assertEquals(0, TypeCompletion.percentOfType(emptyList(), "novel"))
        // 作用域隔离混排
        val mixed = entries + listOf(
            entry("v:1", type = "novel", progress = prog("v:1", 10L, 10L)),
            entry("v:2", type = "novel"),
            entry("v:3", type = "video", progress = prog("v:3", 10L, 10L))
        )
        assertEquals(50, TypeCompletion.scopedPercentOfType(mixed, "local", "novel"))
        assertEquals(50, TypeCompletion.scopedPercentOfType(mixed, "vault", "novel"))
        assertEquals(100, TypeCompletion.scopedPercentOfType(mixed, "vault", "video"))
        assertEquals(0, TypeCompletion.scopedPercentOfType(mixed, "local", "video"))
        assertEquals(50, TypeCompletion.scopedPercentOfType(mixed, "", "novel"))
    }
}
