package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第 170 批：SubtitleTextCodec 解码口径复算（UTF-8 原样、GBK 与 Latin-1 恢复、UTF-16LE/BE BOM 恢复）
// 与轨道菜单可用口径复算。SubtitleTextCodec 纯 JVM（java.nio.charset），不需要 Robolectric。
class BmeBatch170SubtitleCodecTest {

    @Test fun utf8StaysOk() {
        val bytes = "1\n00:00:01,000 --> 00:00:02,000\n你好\n".toByteArray(Charsets.UTF_8)
        val d = SubtitleTextCodec.decode(bytes)
        assertEquals(SubtitleTextCodec.Status.OK, d.status)
        assertFalse(SubtitleTextCodec.needsUtf8Copy(d))
        assertTrue(d.text.contains("你好"))
    }

    @Test fun gbkRecoversChinese() {
        // GBK 编码的中文台词：严格 UTF-8 必失败，走 GBK 恢复且标记需要 UTF-8 副本（延迟为 0 也写副本）
        val bytes = "1\n00:00:01,000 --> 00:00:02,000\n中文台词测试\n".toByteArray(charset("GBK"))
        val d = SubtitleTextCodec.decode(bytes)
        assertEquals(SubtitleTextCodec.Status.RECOVERED, d.status)
        assertTrue(SubtitleTextCodec.needsUtf8Copy(d))
        assertTrue(d.text.contains("中文台词测试"))
        assertFalse(d.text.contains('\uFFFD'))
    }

    @Test fun utf16BomRecovers() {
        val body = "字幕内容\n"
        val leBody = body.toByteArray(Charsets.UTF_16LE)
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + leBody
        val dle = SubtitleTextCodec.decode(le)
        assertEquals(SubtitleTextCodec.Status.RECOVERED, dle.status)
        assertTrue(dle.text.contains("字幕内容"))
        val beBody = body.toByteArray(Charsets.UTF_16BE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + beBody
        val dbe = SubtitleTextCodec.decode(be)
        assertEquals(SubtitleTextCodec.Status.RECOVERED, dbe.status)
        assertTrue(dbe.text.contains("字幕内容"))
    }

    @Test fun latin1FallbackNeverThrows() {
        // 任意非法字节序列不抛错：GBK 解码亦失败的高位字节走 Latin-1 恢复文本
        val d = SubtitleTextCodec.decode(byteArrayOf(0x61, 0xFF.toByte(), 0xFE.toByte(), 0x62))
        assertEquals(SubtitleTextCodec.Status.RECOVERED, d.status)
        assertTrue(d.text.isNotEmpty())
    }

    @Test fun hintsDistinguishUnreadableVsNoCues() {
        assertTrue(SubtitleTextCodec.unreadableHint().contains("不可读"))
        assertTrue(SubtitleTextCodec.noCuesHint().contains("解析不到"))
        assertFalse(SubtitleTextCodec.unreadableHint() == SubtitleTextCodec.noCuesHint())
    }

    private fun audio(sel: Boolean) =
        MediaTracks.TrackInfo(MediaTracks.KIND_AUDIO, 0, 0, "zh", "", 0, 2, "audio/mp4a-latm", false, sel, true)
    private fun text() =
        MediaTracks.TrackInfo(MediaTracks.KIND_TEXT, 1, 0, "zh", "", 0, 0, "text/vtt", false, true, true)

    @Test fun trackMenuEnabledForSingleAudio() {
        // 单音轨无字幕：旧 hasMultipleTracks 为 false（可切换口径不变），菜单可用口径为 true（可点开看当前轨）
        val single = listOf(audio(true))
        assertFalse(MediaTracks.hasMultipleTracks(single))
        assertTrue(MediaTracks.isTrackMenuEnabled(single))
        assertEquals("", MediaTracks.menuHint(single))
        assertEquals(1, MediaTracks.audioTracks(single).size)
        // 无任何轨：菜单禁用且提示行给出明确文案
        assertFalse(MediaTracks.isTrackMenuEnabled(emptyList()))
        assertEquals("当前视频没有音轨/字幕轨可显示", MediaTracks.menuHint(emptyList()))
        // 仅内嵌字幕无音轨（异常容器）：菜单可用
        assertTrue(MediaTracks.isTrackMenuEnabled(listOf(text())))
    }
}
