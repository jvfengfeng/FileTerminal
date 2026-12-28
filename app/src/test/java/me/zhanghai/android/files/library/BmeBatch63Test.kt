package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.MediaTracks
import me.zhanghai.android.files.ui.player.SubtitleDelay
import me.zhanghai.android.files.ui.player.SubtitleSourceMode
import me.zhanghai.android.files.ui.player.SubtitleTimeShift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch63Test {

    @Test fun delayClampAndSnap() {
        assertEquals(5000, SubtitleDelay.clamp(9000))
        assertEquals(-5000, SubtitleDelay.clamp(-9000))
        assertEquals(0, SubtitleDelay.snap(200))
        assertEquals(500, SubtitleDelay.snap(700))
        assertEquals(-500, SubtitleDelay.snap(-700))
        assertEquals(5000, SubtitleDelay.snap(99999))
        assertEquals(-5000, SubtitleDelay.snap(-99999))
        assertTrue(SubtitleDelay.isOnGrid(1500))
        assertFalse(SubtitleDelay.isOnGrid(1200))
    }

    @Test fun delayStepAndNegative() {
        assertEquals(0, SubtitleDelay.step(0, 0))
        assertEquals(500, SubtitleDelay.step(0, 1))
        assertEquals(-500, SubtitleDelay.step(0, -1))
        assertEquals(5000, SubtitleDelay.step(5000, 1))
        assertEquals(-5000, SubtitleDelay.step(-5000, -1))
        assertEquals(1000, SubtitleDelay.step(500, 1))
        assertEquals(0, SubtitleDelay.step(-500, 1))
    }

    @Test fun delayRestoreAndKeyIsolation() {
        // 缺键回退 0；存量超限钳制；非网格存量吸附
        assertEquals(0, SubtitleDelay.restore(false, 3000L))
        assertEquals(5000, SubtitleDelay.restore(true, 99999L))
        assertEquals(-5000, SubtitleDelay.restore(true, -99999L))
        assertEquals(500, SubtitleDelay.restore(true, 700L))
        // 条目键隔离：本地路径与保险箱 nodeId 前缀不同、键不同
        val localKey = SubtitleDelay.prefKey("f:/sdcard/a.mp4")
        val vaultKey = SubtitleDelay.prefKey("v:node-1")
        assertEquals("__subtitle_delay__f:/sdcard/a.mp4", localKey)
        assertEquals("__subtitle_delay__v:node-1", vaultKey)
        assertFalse(localKey == vaultKey)
        assertFalse(SubtitleDelay.prefKey("f:/sdcard/a.mp4") == SubtitleDelay.prefKey("v:/sdcard/a.mp4"))
    }

    @Test fun delayLabel() {
        assertEquals("字幕延迟 0s", SubtitleDelay.label(0))
        assertEquals("字幕延迟 +0.5s", SubtitleDelay.label(500))
        assertEquals("字幕延迟 +1.5s", SubtitleDelay.label(1500))
        assertEquals("字幕延迟 -2.0s", SubtitleDelay.label(-2000))
        assertEquals("字幕延迟 +5.0s", SubtitleDelay.label(9000))
        assertEquals("重置延迟", SubtitleDelay.resetLabel())
        assertFalse(SubtitleDelay.isAdjustable(false))
        assertTrue(SubtitleDelay.isAdjustable(true))
    }

    @Test fun timeShiftSrt() {
        val srt = "1\n00:00:01,000 --> 00:00:03,000\n你好\n\n2\n00:00:04,500 --> 00:00:06,000\n世界\n"
        assertEquals(srt, SubtitleTimeShift.shiftSrt(srt, 0))
        val fwd = SubtitleTimeShift.shiftSrt(srt, 1500)
        assertTrue(fwd.contains("00:00:02,500 --> 00:00:04,500"))
        assertTrue(fwd.contains("00:00:06,000 --> 00:00:07,500"))
        assertTrue(fwd.contains("你好"))
        // 负延迟钳制到 0，不产生负时间戳
        val back = SubtitleTimeShift.shiftSrt(srt, -5000)
        assertTrue(back.contains("00:00:00,000 --> 00:00:00,000"))
        assertFalse(back.contains("00:-"))
        // 提前 0.5s
        val back2 = SubtitleTimeShift.shiftSrt(srt, -500)
        assertTrue(back2.contains("00:00:00,500 --> 00:00:02,500"))
    }

    @Test fun timeShiftVtt() {
        val vtt = "WEBVTT\n\n00:01.000 --> 00:03.000\nHello\n"
        val out = SubtitleTimeShift.shiftVtt(vtt, 1000)
        assertTrue(out.startsWith("WEBVTT"))
        assertTrue(out.contains("00:02.000 --> 00:04.000"))
        assertTrue(out.contains("Hello"))
        val out2 = SubtitleTimeShift.shiftVtt(vtt, -5000)
        assertTrue(out2.contains("00:00.000 --> 00:00.000"))
    }

    @Test fun shiftedCueClamp() {
        val a = SubtitleTimeShift.shiftedCue(1000L, 3000L, 1500)
        assertEquals(2500L, a[0]); assertEquals(4500L, a[1])
        val b = SubtitleTimeShift.shiftedCue(1000L, 3000L, -5000)
        // #214 复算统一口径：s=max(0,1000-5000)=0、e=max(0,3000-5000)=0 → e<=s 兜 +1000 → [0,1000]（旧断言 [0,0] 为零长口径已随第119批废止）
        assertEquals(0L, b[0]); assertEquals(1000L, b[1])
        val c = SubtitleTimeShift.shiftedCue(1000L, 1200L, -500)
        assertEquals(500L, c[0]); assertEquals(700L, c[1])
    }

    private fun audio(lang: String, label: String, ch: Int, sel: Boolean, g: Int = 0, ti: Int = 0, ext: Boolean = false, role: Int = 0) =
        MediaTracks.TrackInfo(MediaTracks.KIND_AUDIO, g, ti, lang, label, role, ch, "audio/mp4a-latm", ext, sel, true)

    private fun text(lang: String, label: String, sel: Boolean, g: Int = 0, ti: Int = 0, ext: Boolean = false, role: Int = 0) =
        MediaTracks.TrackInfo(MediaTracks.KIND_TEXT, g, ti, lang, label, role, 0, "text/vtt", ext, sel, true)

    @Test fun trackDescribe() {
        assertEquals("双声道", MediaTracks.channelText(2))
        assertEquals("单声道", MediaTracks.channelText(1))
        assertEquals("6 声道", MediaTracks.channelText(6))
        assertEquals("", MediaTracks.channelText(0))
        assertEquals("", MediaTracks.channelText(-1))
        assertEquals("音轨 zh · 双声道", MediaTracks.describe(audio("zh", "", 2, true), 0))
        assertEquals("音轨 ja · 标题 · 6 声道", MediaTracks.describe(audio("ja", "标题", 6, false), 1))
        assertEquals("字幕轨 en", MediaTracks.describe(text("en", "", false), 2))
        assertEquals("字幕轨 #3", MediaTracks.describe(text("", "", false), 2))
        assertTrue(MediaTracks.describe(text("zh", "外挂文件", false, ext = true), 0).contains("外挂"))
        assertTrue(MediaTracks.describe(text("en", "", false, role = MediaTracks.ROLE_CAPTION), 0).contains("听障字幕"))
        assertTrue(MediaTracks.describe(audio("en", "", 2, false, role = MediaTracks.ROLE_DESCRIBES_VIDEO), 0).contains("解说"))
        // 视频轨不进入口径（调用方过滤，此处验证 kind 过滤）
        val video = MediaTracks.TrackInfo(2, 0, 0, "", "", 0, 0, "video/mp4", false, true, true)
        assertEquals(1, MediaTracks.audioTracks(listOf(video, audio("zh", "", 2, true))).size)
    }

    @Test fun trackSelectionState() {
        val tracks = listOf(
            audio("zh", "", 2, true, 0, 0),
            audio("en", "", 2, false, 0, 1),
            text("zh", "", false, 1, 0),
            text("en", "", true, 1, 1),
            text("", "file.srt", false, 2, 0, ext = true)
        )
        assertEquals(2, MediaTracks.audioTracks(tracks).size)
        assertEquals(3, MediaTracks.textTracks(tracks).size)
        assertEquals(2, MediaTracks.embeddedTextTracks(tracks).size)
        assertEquals(1, MediaTracks.externalTextTracks(tracks).size)
        assertEquals("en", MediaTracks.selectedTextTrack(tracks)?.language)
        assertEquals("zh", MediaTracks.selectedAudioTrack(tracks)?.language)
        assertTrue(MediaTracks.hasMultipleTracks(tracks))
        assertEquals("", MediaTracks.menuHint(tracks))
        val single = listOf(audio("zh", "", 2, true, 0, 0))
        assertFalse(MediaTracks.hasMultipleTracks(single))
        // 第 170 批：单音轨菜单可用口径为 true，menuHint 对单音轨返回空串（提示行只在无任何轨时出现）
        assertTrue(MediaTracks.isTrackMenuEnabled(single))
        assertEquals("", MediaTracks.menuHint(single))
        assertNull(MediaTracks.selectedTextTrack(single))
    }

    @Test fun subtitleSourceMutualExclusion() {
        assertEquals(SubtitleSourceMode.MODE_EMBEDDED, SubtitleSourceMode.modeForEmbeddedSelection())
        assertEquals(SubtitleSourceMode.MODE_EXTERNAL, SubtitleSourceMode.modeForExternalSelection())
        assertEquals(SubtitleSourceMode.MODE_NONE, SubtitleSourceMode.modeForClosed())
        // 选内嵌后外挂不被选、内嵌被选
        assertTrue(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_EMBEDDED, false, true))
        assertFalse(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_EMBEDDED, true, true))
        // 选外挂后内嵌不被选、外挂被选
        assertTrue(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_EXTERNAL, true, true))
        assertFalse(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_EXTERNAL, false, true))
        // 关闭后皆不选；未选中的轨在任何模式都不选
        assertFalse(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_NONE, false, true))
        assertFalse(SubtitleSourceMode.shouldSelect(SubtitleSourceMode.MODE_EMBEDDED, false, false))
        assertTrue(SubtitleSourceMode.isEmbeddedActive(1))
        assertTrue(SubtitleSourceMode.isExternalActive(2))
        assertEquals("字幕关", SubtitleSourceMode.label(0))
    }
}