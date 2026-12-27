package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaReadingTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch26Test {

    // ---- 任务 1 漫画预计阅读时长（每页秒数档位、剩余页数钳制、ceil 口径） ----
    @Test fun mangaReadingTimeRules() {
        assertEquals(20, MangaReadingTime.DEFAULT_SEC_PER_PAGE)
        assertEquals(1, MangaReadingTime.DEFAULT_INDEX)
        assertEquals(MangaReadingTime.DEFAULT_INDEX, MangaReadingTime.restoreIndex(99))
        assertEquals(MangaReadingTime.DEFAULT_INDEX, MangaReadingTime.restoreIndex(-1))
        assertEquals(10, MangaReadingTime.secondsPerPageOf(0))
        assertEquals(20, MangaReadingTime.secondsPerPageOf(1))
        assertEquals(30, MangaReadingTime.secondsPerPageOf(2))
        assertEquals(45, MangaReadingTime.secondsPerPageOf(3))
        assertEquals(20, MangaReadingTime.secondsPerPageOf(99))
        assertEquals("10 秒/页", MangaReadingTime.label(0))
        assertEquals("45 秒/页", MangaReadingTime.label(3))
        assertEquals("20 秒/页", MangaReadingTime.label(99))
        // 步进钳制不回绕
        assertEquals(0, MangaReadingTime.step(0, -1))
        assertEquals(3, MangaReadingTime.step(3, 1))
        assertEquals(2, MangaReadingTime.step(1, 1))
        assertEquals(0, MangaReadingTime.step(1, -5))
        assertEquals(3, MangaReadingTime.step(1, 5))
        assertEquals("reading_time_index", MangaReadingTime.PREF_KEY)
        // 剩余页数：total-current-1，越界钳制
        assertEquals(0, MangaReadingTime.remainingPages(9, 10))
        assertEquals(9, MangaReadingTime.remainingPages(0, 10))
        assertEquals(0, MangaReadingTime.remainingPages(0, 1))
        assertEquals(0, MangaReadingTime.remainingPages(5, 0))
        assertEquals(0, MangaReadingTime.remainingPages(5, -3))
        assertEquals(9, MangaReadingTime.remainingPages(-5, 10))
        assertEquals(0, MangaReadingTime.remainingPages(99, 10))
        // 剩余分钟手算：99 页×20 秒=1980 秒=33 分钟整
        assertEquals(33L, MangaReadingTime.remainingMinutes(0, 100, 20))
        // 10 页在第 0 页：剩余 9 页×30 秒=270 秒=4.5 -> ceil 5
        assertEquals(5L, MangaReadingTime.remainingMinutes(0, 10, 30))
        // 缺省每页 20 秒：9 页×20=180 秒=3 分钟
        assertEquals(3L, MangaReadingTime.remainingMinutes(0, 10))
        // 末页/无页 -> 0 分钟；每页秒数钳 ≥1：9 页×1 秒=9 秒 -> ceil 1 分钟
        assertEquals(0L, MangaReadingTime.remainingMinutes(9, 10, 20))
        assertEquals(0L, MangaReadingTime.remainingMinutes(0, 0, 20))
        assertEquals(1L, MangaReadingTime.remainingMinutes(0, 10, 0))
        // 文案：<60「剩余约 X 分钟」；≥60「约 H 小时 [Y 分钟]」；无页数空串
        assertEquals("剩余约 33 分钟", MangaReadingTime.remainingLine(0, 100, 20))
        assertEquals("剩余约 0 分钟", MangaReadingTime.remainingLine(9, 10, 20))
        // 360 页第 0 页：剩余 359×20=7180 秒=119.67 -> ceil 120 分钟 -> 约 2 小时
        assertEquals("剩余约 2 小时", MangaReadingTime.remainingLine(0, 360, 20))
        // 183 页第 0 页：剩余 182×20=3640 秒=60.67 -> ceil 61 分钟 -> 约 1 小时 1 分钟
        assertEquals("剩余约 1 小时 1 分钟", MangaReadingTime.remainingLine(0, 183, 20))
        assertEquals("", MangaReadingTime.remainingLine(0, 0, 20))
    }

    // ---- 任务 2 小说目录章节字数（内存统计口径、千字格式化、空章） ----
    @Test fun chapterWordCountRules() {
        assertEquals(0L, ChapterWordCount.clamp(0L))
        assertEquals(0L, ChapterWordCount.clamp(-100L))
        assertEquals(2500L, ChapterWordCount.clamp(2500L))
        // <1000 原样「N 字」
        assertEquals("0 字", ChapterWordCount.format(0L))
        assertEquals("0 字", ChapterWordCount.format(-5L))
        assertEquals("999 字", ChapterWordCount.format(999L))
        assertEquals("1 字", ChapterWordCount.format(1L))
        // ≥1000 一位小数千字：1000->1.0，2500->2.5，12345->12.3（12.345 四舍五入到 12.3）
        assertEquals("1.0 千字", ChapterWordCount.format(1000L))
        assertEquals("2.5 千字", ChapterWordCount.format(2500L))
        assertEquals("12.3 千字", ChapterWordCount.format(12345L))
        // 10999 -> 10.999 -> 11.0 千字（进位）
        assertEquals("11.0 千字", ChapterWordCount.format(10999L))
        // 后缀：合法章「（N 字）」；越界/无章空串
        assertEquals("（2500 千字）".replace("2500 千字", "2.5 千字"), ChapterWordCount.suffix(0, 10, 2500L))
        assertEquals("（0 字）", ChapterWordCount.suffix(0, 10, 0L))
        assertEquals("", ChapterWordCount.suffix(-1, 10, 100L))
        assertEquals("", ChapterWordCount.suffix(10, 10, 100L))
        assertEquals("", ChapterWordCount.suffix(0, 0, 100L))
    }

    // ---- 任务 3 视频书签备注（规范化/截断/变更判定、保险箱禁用） ----
    @Test fun videoBookmarkNoteRules() {
        assertTrue(VideoBookmarkNote.canEdit("f:/sdcard/a.mp4"))
        assertFalse(VideoBookmarkNote.canEdit("v:node1"))
        assertTrue(VideoBookmarkNote.isVaultKey("v:x"))
        assertFalse(VideoBookmarkNote.isVaultKey("f:/x"))
        // 规范化复用 EntryNotes：trim + 至多 200 字
        assertEquals("", VideoBookmarkNote.normalize(null))
        assertEquals("", VideoBookmarkNote.normalize("   "))
        assertEquals("hi", VideoBookmarkNote.normalize("  hi  "))
        assertEquals("a".repeat(200), VideoBookmarkNote.normalize("a".repeat(300)))
        assertEquals(200, VideoBookmarkNote.normalize("a".repeat(300)).length)
        // 清除判定
        assertTrue(VideoBookmarkNote.isClear(""))
        assertTrue(VideoBookmarkNote.isClear(null))
        assertFalse(VideoBookmarkNote.isClear("x"))
        // 变更判定：先规范化截断再比较（与 BatchNote 同口径）
        assertFalse(VideoBookmarkNote.wouldChange("a".repeat(200), "a".repeat(300)))
        assertTrue(VideoBookmarkNote.wouldChange("a".repeat(200), "b"))
        assertFalse(VideoBookmarkNote.wouldChange(" hi ", "hi"))
        assertTrue(VideoBookmarkNote.wouldChange("hi", ""))
        assertFalse(VideoBookmarkNote.wouldChange("", "  "))
        // 摘要：空备注空串；短备注原样；长备注截断到 40 字加省略号
        assertEquals("", VideoBookmarkNote.summary(""))
        assertEquals("hi", VideoBookmarkNote.summary("hi"))
        assertEquals("a".repeat(40) + "\u2026", VideoBookmarkNote.summary("a".repeat(50)))
        // withNote：按时间点设置/清除，未找到原样，顺序与时间不变
        val a = VideoBookmark(positionMs = 90_000L, createdAt = 2L)
        val b = VideoBookmark(positionMs = 30_000L, createdAt = 1L)
        val list = listOf(b, a)
        val noted = VideoBookmarks.withNote(list, a, "  精彩回放  ")
        assertEquals("精彩回放", noted[1].note)
        assertEquals(90_000L, noted[1].positionMs)
        assertEquals(2L, noted[1].createdAt)
        assertEquals("", noted[0].note)
        // 超长截断 200
        assertEquals(200, VideoBookmarks.withNote(list, b, "x".repeat(300))[0].note.length)
        // 空规范化=清除备注
        assertEquals("", VideoBookmarks.withNote(noted, a, "   ")[1].note)
        // 未找到时间点原样返回（同一列表内容）
        assertEquals(list, VideoBookmarks.withNote(list, VideoBookmark(123L, 9L), "x"))
        // normalize 同时规范化 note 字段
        assertEquals("hi", VideoBookmarks.normalize(VideoBookmark(100L, 1L, "  hi  ")).note)
    }
}
