package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoSubtitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch9Test {

    // ---- 任务 1 小说书签摘录搜索过滤纯逻辑 ----
    @Test fun novelBookmarkFilterByExcerpt() {
        val list = listOf(
            NovelBookmark(0, 0.1f, 2, 100L, "月光如水 翠竹清幽"),
            NovelBookmark(1, 0.5f, 0, 200L, "Hello World 的清晨"),
            NovelBookmark(2, 0.9f, -1, 300L, "")
        )
        // 空关键词返回全部（含摘录为空）
        assertEquals(list, NovelBookmarks.filterByExcerpt(list, ""))
        assertEquals(list, NovelBookmarks.filterByExcerpt(list, "   "))
        assertEquals(list, NovelBookmarks.filterByExcerpt(list, null))
        // 摘录子串（中文、大小写不敏感）
        assertEquals(listOf(list[0]), NovelBookmarks.filterByExcerpt(list, "月光"))
        assertEquals(listOf(list[1]), NovelBookmarks.filterByExcerpt(list, "hello"))
        assertEquals(listOf(list[1]), NovelBookmarks.filterByExcerpt(list, "WORLD"))
        // 位置文案可搜（章节；段落 -1 时不误中段落文案）
        assertEquals(listOf(list[2]), NovelBookmarks.filterByExcerpt(list, "第 3 章"))
        assertEquals(listOf(list[0]), NovelBookmarks.filterByExcerpt(list, "第 3 段"))
        // 无命中与摘录为空的非空关键词过滤
        assertTrue(NovelBookmarks.filterByExcerpt(list, "不存在").isEmpty())
        assertEquals("", NovelBookmarks.normalizeQuery(null))
        assertEquals("hello", NovelBookmarks.normalizeQuery("  HeLLo "))
        // matches：空查询恒命中；摘录为空时非空查询仅位置文案可命中
        assertTrue(NovelBookmarks.matches(list[2], ""))
        assertTrue(NovelBookmarks.matches(list[2], "第 3 章"))
        assertFalse(NovelBookmarks.matches(list[2], "月光"))
    }

    // ---- 任务 2 视频外挂字幕匹配纯逻辑 ----
    @Test fun videoSubtitleCandidates() {
        val siblings = listOf(
            "movie.mp4", "movie.srt", "movie.zh.vtt", "MOVIE.EN.SRT",
            "other.srt", "movie.txt", "movie.ass", "movie2.srt"
        )
        assertEquals(
            listOf("MOVIE.EN.SRT", "movie.srt", "movie.zh.vtt"),
            VideoSubtitles.candidatesFor("movie.mp4", siblings, isVault = false)
        )
        // 保险箱不扫描（同目录明文字幕一律不认）
        assertTrue(VideoSubtitles.candidatesFor("movie.mp4", siblings, isVault = true).isEmpty())
        // 无同名时为空；带路径的视频名按文件名匹配
        assertTrue(VideoSubtitles.candidatesFor("nomatch.mp4", siblings, false).isEmpty())
        assertEquals(listOf("movie.srt"), VideoSubtitles.candidatesFor("/data/movie.mp4", listOf("movie.srt"), false))
        assertEquals("srt", VideoSubtitles.extensionOf("A.SRT"))
        assertEquals("", VideoSubtitles.extensionOf("noext"))
        assertTrue(VideoSubtitles.isSupportedExtension("a.vtt"))
        assertFalse(VideoSubtitles.isSupportedExtension("a.ass"))
        assertEquals("application/x-subrip", VideoSubtitles.mimeTypeFor("a.srt"))
        assertEquals("text/vtt", VideoSubtitles.mimeTypeFor("a.VTT"))
        assertNull(VideoSubtitles.mimeTypeFor("a.txt"))
        assertEquals("zh", VideoSubtitles.languageOf("movie.mp4", "movie.zh.srt"))
        assertEquals("", VideoSubtitles.languageOf("movie.mp4", "movie.srt"))
        assertEquals("", VideoSubtitles.languageOf("movie.mp4", "other.srt"))
    }

    // ---- 任务 3 分组重命名校验纯逻辑 ----
    @Test fun groupNameValidationRules() {
        val existing = listOf("科幻", "Mystery")
        // 空/纯空白
        assertEquals(GroupNameValidation.Status.EMPTY, GroupNameValidation.validate("", existing).status)
        assertEquals(GroupNameValidation.Status.EMPTY, GroupNameValidation.validate("   ", existing).status)
        assertEquals(GroupNameValidation.Status.EMPTY, GroupNameValidation.validate(null, existing).status)
        // 重名（大小写不敏感、trim 后比较）；返回归一化名
        val dup = GroupNameValidation.validate(" mystery ", existing)
        assertEquals(GroupNameValidation.Status.DUPLICATE, dup.status)
        assertEquals("mystery", dup.normalizedName)
        assertEquals(GroupNameValidation.Status.DUPLICATE, GroupNameValidation.validate("科幻", existing).status)
        // 合法新名：trim 归一化
        val ok = GroupNameValidation.validate("  悬疑 ", existing)
        assertEquals(GroupNameValidation.Status.OK, ok.status)
        assertEquals("悬疑", ok.normalizedName)
        // 重命名排除自身后：原名/仅改大小写合法
        val othersExcludingSelf = listOf("科幻")
        assertEquals(GroupNameValidation.Status.OK, GroupNameValidation.validate("MYSTERY", othersExcludingSelf).status)
        assertEquals(GroupNameValidation.Status.OK, GroupNameValidation.validate("Mystery", othersExcludingSelf).status)
        assertEquals("科幻", GroupNameValidation.normalize("  科幻  "))
        assertFalse(GroupNameValidation.isDuplicate("", existing))
    }
}
