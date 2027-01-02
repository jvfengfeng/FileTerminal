package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第532批：音频播放器歌词（含外挂字幕搜索面）UI 复查纯逻辑（手工核算）。
// 1) hitRowContentDescription532：命中钮读屏回 hitLine 全文，视觉2行省略不变。
// 2) noResultLine532：无结果回显 trim 关键词，空词回旧整句防空引号（与517同口径）。
// 既有口径回归：497 .lrc候选与保险箱守卫、324延迟定位与分数位、119坏cue钳制、170解码器。
// 注：本应用歌词无独立同步面板，.lrc 经同名候选进字幕搜索面，本批不虚构新面板。
class BmeBatch532AudioLyricsUiTest {

    private fun hit532(startMs: Long, text: String) =
        SubtitleSearch.Hit(SubtitleSearch.Cue(startMs, startMs + 2000L, text), 0)

    @Test fun hitRowContentDescription() {
        // hitLine 全文（formatTime · 台词）经 trim 回全文
        assertEquals("01:05 · 夜空中最亮的星", SubtitleSearch.hitRowContentDescription532(SubtitleSearch.hitLine(hit532(65000L, "夜空中最亮的星"))))
        assertEquals("台词全文", SubtitleSearch.hitRowContentDescription532("  台词全文  "))
        assertEquals("", SubtitleSearch.hitRowContentDescription532("   "))
        assertEquals("", SubtitleSearch.hitRowContentDescription532(""))
    }

    @Test fun noResultLine() {
        assertEquals("没有匹配「星星」的台词。", SubtitleSearch.noResultLine532("星星"))
        assertEquals("没有匹配「星星」的台词。", SubtitleSearch.noResultLine532("  星星  "))
        assertEquals("没有匹配「a b」的台词。", SubtitleSearch.noResultLine532("a b"))
        // 空词回旧整句不拼空引号
        assertEquals("无符合条件的台词。", SubtitleSearch.noResultLine532(""))
        assertEquals("无符合条件的台词。", SubtitleSearch.noResultLine532(null))
        assertEquals("无符合条件的台词。", SubtitleSearch.noResultLine532("   "))
    }

    @Test fun regression497_324_119_170() {
        // 497：.lrc 同名候选与保险箱空守卫逐值不变
        assertTrue(VideoSubtitles.isSupportedExtension("song.lrc"))
        assertTrue(VideoSubtitles.candidatesFor("song.mp3", listOf("song.lrc", "song.srt", "other.lrc"), isVault = false).contains("song.lrc"))
        assertEquals(emptyList<String>(), VideoSubtitles.candidatesFor("song.mp3", listOf("song.lrc"), isVault = true))
        // 324：延迟定位（提前 seek）与分数位十进制补齐不变
        assertEquals(60000L, SubtitleSearch.seekTargetMs(hit532(65000L, "x"), 5000))
        assertEquals(0L, SubtitleSearch.seekTargetMs(hit532(1000L, "x"), 5000))
        assertEquals(500L, SubtitleSearch.fracMs("5"))
        // 119：损坏 cue（end<=start）钳最小窗口入列不变
        val cues = SubtitleSearch.parseCues("1\n00:00:05,000 --> 00:00:05,000\n台词\n", isVtt = false)
        assertEquals(1, cues.size)
        assertTrue(cues[0].endMs - cues[0].startMs >= 1000L)
        // 170：解码状态与提示句逐值不变
        assertEquals("字幕已加载但解析不到任何台词条目（可能不是有效的 .srt/.vtt，或文件已损坏）。", SubtitleTextCodec.noCuesHint())
        assertEquals(SubtitleTextCodec.Status.OK, SubtitleTextCodec.decode("plain".toByteArray(Charsets.UTF_8)).status)
        // 计数行口径不变（空词空串）
        assertEquals("", SubtitleSearch.resultSummary("", 0, 10))
        assertEquals("「星」命中 2/10 条", SubtitleSearch.resultSummary("星", 2, 10))
    }
}
