package me.zhanghai.android.files.ui.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.ui.media.CoverCacheKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/** 第497批：音频播放队列与歌词封面联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/setProgress/migrateLocalKey/getProgress、
 *  VideoQueue/VideoAutoNext/VideoLoop/AudioPlaybackGuard/VideoSubtitles/SubtitleTextCodec/
 *  CoverCacheKeys 纯逻辑与真实文件搬运对账（PlayerActivity 的 Media3 队列依赖服务与对话框
 *  不可在 JVM 直驱，故以其同一纯逻辑判定入口与队列编辑函数对账，见各用例注释）。
 *  本批真 bug（以单测要求锁死）：
 *  1) 同名歌词 .lrc 不匹配：VideoSubtitles 仅认 .srt/.vtt，音频同名 .lrc 歌词提示与搜索解析漏检；
 *     保险箱仍恒空不扫描明文。修法：支持集加 .lrc（mime text/plain），PlayerActivity 只让它走歌词搜索解析、
 *     不进 Media3 字幕轨配置。
 *  2) 随机模式无纯逻辑口径：三态只有顺序连播与单曲循环，无不重复当前的随机下一首判定。
 *     修法：VideoQueue.shuffledNextIndex（种子确定性、候选为除当前外全部、空表与单集回 -1）。
 *  3) 刷新封面指纹变体清除口径无纯逻辑对账：指纹非空时刷新须同清指纹键与裸键、且永不清自定义变体。
 *     修法：CoverCacheKeys.keysToInvalidateOnRefresh497 纯判定与执行层前缀清理同口径。
 *  其余面锁死为既有口径：队列增删移位后当前索引修正、循环单曲与列表连播互斥、播完自动下一首与队列尾停止、
 *  条目删除与保险箱彻底删除后队列无幽灵、改名迁移后队列跟随、歌词编码识别、封面缓存 key 与改名联动、
 *  保险箱音频标题锁定态不泄露。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch497AudioQueueLyricsCoverConsistencyTest {

    private lateinit var context: Context
    private lateinit var workDir497: File

    @Before fun setUp497() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        workDir497 = File(context.filesDir, "batch497").apply { mkdirs() }
        MediaLibrary.init(context)
    }

    @After fun tearDown497() {
        workDir497.deleteRecursively()
    }

    @Test fun shuffledNextNeverRepeatsCurrent() {
        assertEquals(-1, VideoQueue.shuffledNextIndex(0, 1, 123L))
        assertEquals(-1, VideoQueue.shuffledNextIndex(0, 0, 123L))
        assertEquals(-1, VideoQueue.shuffledNextIndex(5, 1, 7L))
        // 手工核算：size=4 cur=1 候选 [0,2,3]，种子 0->候选0=0，1->2，2->3，3->0（mod 3 回绕）
        assertEquals(0, VideoQueue.shuffledNextIndex(1, 4, 0L))
        assertEquals(2, VideoQueue.shuffledNextIndex(1, 4, 1L))
        assertEquals(3, VideoQueue.shuffledNextIndex(1, 4, 2L))
        assertEquals(0, VideoQueue.shuffledNextIndex(1, 4, 3L))
        // 负种子钳 0 同种子 0 结果
        assertEquals(0, VideoQueue.shuffledNextIndex(1, 4, -5L))
        assertEquals(2, VideoQueue.nextIndex(1, 4, 1))
        assertEquals(-1, VideoQueue.nextIndex(3, 4, 1))
        assertEquals(0, VideoQueue.shuffledNextIndex(3, 4, 0L))
    }

    @Test fun lrcCandidatesAndVaultGuard() {
        val siblings497 = listOf("song497.mp3", "song497.lrc", "song497.srt", "song497.en.lrc", "other497.lrc", "song497.txt")
        val cands497 = VideoSubtitles.candidatesFor("song497.mp3", siblings497, false)
        assertTrue(cands497.contains("song497.lrc"))
        assertTrue(cands497.contains("song497.en.lrc"))
        assertTrue(cands497.contains("song497.srt"))
        assertFalse(cands497.contains("other497.lrc"))
        assertFalse(cands497.contains("song497.txt"))
        assertTrue(VideoSubtitles.candidatesFor("song497.mp3", siblings497, true).isEmpty())
        assertEquals("text/plain", VideoSubtitles.mimeTypeFor("song497.lrc"))
        assertTrue(VideoSubtitles.isSupportedExtension("song497.LRC"))
        assertTrue(VideoSubtitles.isSupportedExtension("song497.srt"))
        assertFalse(VideoSubtitles.isSupportedExtension("song497.mp3"))
    }

    @Test fun lyricsCodecAndCuesRoundTrip() {
        val lrcText497 = "[ti:Song497]\n[ar:Singer]\n[00:12.00]first497\n"
        val dec497 = SubtitleTextCodec.decode(lrcText497.toByteArray(Charsets.UTF_8))
        assertTrue(dec497.text.contains("first497"))
        assertEquals(SubtitleTextCodec.Status.OK, dec497.status)
        assertFalse(SubtitleTextCodec.needsUtf8Copy(dec497))
        val gbk497 = "[00:01.00]456497".toByteArray(charset("GBK"))
        val decG497 = SubtitleTextCodec.decode(gbk497)
        assertTrue(decG497.text.contains("456497"))
        val file497 = File(workDir497, "song497.lrc")
        file497.writeText(lrcText497, Charsets.UTF_8)
        val read497 = SubtitleTextCodec.decode(Files.readAllBytes(file497.toPath()))
        assertEquals(lrcText497, read497.text)
    }
    @Test fun coverRefreshInvalidationKeys() {
        assertEquals(listOf(CoverCacheKeys.autoKey("f:/a497.mp3", "video")), CoverCacheKeys.keysToInvalidateOnRefresh497("f:/a497.mp3", "video", ""))
        val fp497 = CoverCacheKeys.fingerprint(100L, 200L)
        val keys497 = CoverCacheKeys.keysToInvalidateOnRefresh497("f:/a497.mp3", "video", fp497)
        assertEquals(2, keys497.size)
        assertTrue(keys497.contains(CoverCacheKeys.autoKey("f:/a497.mp3", "video", fp497)))
        assertTrue(keys497.contains(CoverCacheKeys.autoKey("f:/a497.mp3", "video")))
        assertFalse(keys497.any { CoverCacheKeys.isCustomKey(it, "f:/a497.mp3", "video") })
        assertEquals("f1:100:200", fp497)
        assertTrue(CoverCacheKeys.isVaultCacheKey("video|v:n497"))
        assertFalse(CoverCacheKeys.isVaultCacheKey("video|f:/x497.mp3"))
    }

    @Test fun queueEditAndModePureLogicContract() {
        val removed497 = VideoQueue.removeAt(listOf("a", "b", "c"), 2, 2)
        assertEquals(listOf("a", "b"), removed497.items)
        assertEquals(1, removed497.currentIndex)
        assertEquals("c", removed497.removedItem)
        val moved497 = VideoQueue.moveBy(listOf("a", "b", "c"), 0, 2, -1)
        assertEquals(listOf("a", "c", "b"), moved497.items)
        assertEquals(0, moved497.currentIndex)
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(true, true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(true, false))
        assertEquals(VideoPlayMode.OFF, VideoAutoNext.effectiveMode(false, false))
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 2, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.LOOP_ONE, 0, 3))
        assertTrue(VideoLoop.shouldReplayOnEnded(true))
        assertFalse(VideoLoop.shouldReplayOnEnded(false))
    }

    @Test fun renameMigrateAndPurgeQueueHygiene() {
        val oldAbs497 = File(workDir497, "old497.mp3").absolutePath
        val newAbs497 = File(workDir497, "new497.mp3").absolutePath
        val oldKey497 = "f:" + oldAbs497
        val newKey497 = "f:" + newAbs497
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, oldKey497, "old497.mp3"))
        MediaLibrary.setProgress(oldKey497, MediaLibrary.TYPE_VIDEO, "old497.mp3", 7777L, null, 60000L)
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs497, newAbs497))
        assertEquals(7777L, MediaLibrary.getProgress(newKey497)!!.value)
        assertTrue(MediaLibrary.getProgress(oldKey497) == null)
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:p497", "secret497"))
        MediaLibrary.setProgress("v:p497", MediaLibrary.TYPE_VIDEO, "secret497", 555L, null, 60000L)
        assertEquals(1, MediaLibrary.purgeVaultKeys(listOf("v:p497")))
        assertTrue(MediaLibrary.getProgress("v:p497") == null)
        assertEquals(listOf("v:p497"), VideoQueue.dedup(listOf("v:p497", "v:p497", "")))
        assertEquals(listOf("v:k497"), VideoQueue.dedup(listOf("v:k497", "v:k497", "")))
    }

    @Test fun lockedVaultTitleAndPauseGuard() {
        assertTrue(AudioPlaybackGuard.shouldPauseWhenLocked(true, false))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(true, true))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(false, false))
        assertTrue(AudioPlaybackGuard.shouldReleaseWhenLocked(true, false))
        assertTrue(AudioPlaybackGuard.shouldShowAudioCover465(false))
        assertFalse(AudioPlaybackGuard.shouldShowAudioCover465(true))
        assertEquals(99000L, AudioPlaybackGuard.clampResumeSeekMs(150000L, 100000L))
        assertEquals(5000L, AudioPlaybackGuard.residualResumeSeekMs(5000L, 0L))
    }
}
