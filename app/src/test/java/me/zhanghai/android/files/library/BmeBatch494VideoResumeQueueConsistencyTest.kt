package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.ui.player.AudioPlaybackGuard
import me.zhanghai.android.files.ui.player.ResumePrompt
import me.zhanghai.android.files.ui.player.VideoAutoNext
import me.zhanghai.android.files.ui.player.VideoPlayMode
import me.zhanghai.android.files.ui.player.VideoQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 第494批：视频播放列表与续播队列联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/setProgress/getProgress/clearProgress/clearProgressForKeys/
 *  clearRecent/removeRecentWatched/clearRecentWatched/migrateLocalKey/removeFromLibrary/
 *  removeEntriesCompletely/purgeVaultKeys/backupSnapshot/importBackupData 与纯逻辑
 *  VideoQueue.dedup/restoredStart/nextIndex/prevIndex/clampIndex/removeAt/moveBy/clearKeepingCurrent、
 *  VideoAutoNext.effectiveMode/shouldAdvanceOnEnded、ResumePrompt.shouldPrompt/resumePosition、
 *  AudioPlaybackGuard.isCompletedForProgress/clampResumeSeekMs/savedPositionIsCompleted/residualResumeSeekMs。
 *  本批真 bug（以单测锁死）：
 *  1) 播放器自有续播表（player_progress prefs，键为媒体库 key）与媒体库进度双轨：清进度/移除记录/移出媒体库/
 *     彻底删除后此表残留，重进播放器被旧位置拉回；改名迁移不跟随新 key。修法：MediaLibrary 联动入口同删/迁移此表键，
 *     init 启动自愈孤儿键。
 *  2) setProgress 续播位置越界守卫缺失：已知总量时 value 超总量原样落盘（面板百分比越界、恢复 seek 落 ENDED 双标）。
 *     修法：入口钳到 [0,total]，未知总量只钳下界。
 *  3) 备份合并丢弃未登记条目的进度行：直接播放未入媒体库的视频其进度经 setProgress 落盘后，
 *     LibraryBackupMerge.keptProgs 按条目存在性过滤整行丢弃。修法：仅丢弃键为空串的无效进度行。
 *  其余面锁死为既有口径：同目录选集按文件列表既有排序入队（FileList 与 Vault 均传当前排序列表并以 indexOf 定位）、
 *  dedup 保序去重与 restoredStart 映射、连播三态互斥与播完不写中间进度（第224批）、
 *  播完清零走 ENDED 写满值进度、保险箱标题密文落盘锁定占位（第485批）、备份导入经 progress 重建最近行。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch494VideoResumeQueueConsistencyTest {

    private val testKey = ByteArray(32) { (it * 23 + 11).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 5).toByte() }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            c.updateAAD(aad)
            return Base64.getEncoder().encodeToString(nonce + c.doFinal(plaintext.toByteArray(Charsets.UTF_8)))
        }
        override fun open(encoded: String): String? {
            if (!unlocked.value) return null
            return try {
                val bytes = Base64.getDecoder().decode(encoded)
                val dc = Cipher.getInstance("AES/GCM/NoPadding")
                dc.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, 0, 12))
                dc.updateAAD(aad)
                String(dc.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            } catch (e: Exception) { null }
        }
        override fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long { val b = input.readBytes(); val s = seal(String(b, Charsets.UTF_8)) ?: return -1L; val raw = Base64.getDecoder().decode(s); write(raw, 0, raw.size); return b.size.toLong() }
        override fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit) { val raw = input.readBytes(); val plain = open(Base64.getEncoder().encodeToString(raw)) ?: throw java.io.IOException("locked"); val b = plain.toByteArray(Charsets.UTF_8); write(b, 0, b.size) }
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce = ByteArray(12) { (it + 7).toByte() }; val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.updateAAD(aad); return nonce + c.doFinal(data, offset, data.size) }
        override fun openChunk(sealed: ByteArray): ByteArray { if (!unlocked.value) throw java.io.IOException("locked"); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12)); c.updateAAD(aad); return c.doFinal(sealed, 12, sealed.size - 12) }
        fun lockNow() { unlocked.value = false }
        fun unlockNow() { unlocked.value = true }
    }

    @After fun tearDown() { VaultMetadataCiphers.cipher = null; VaultMetadataCiphers.onUnlocked = null; VaultMetadataCiphers.onLocked = null }

    private lateinit var context: Context
    private lateinit var cipher: TestCipher

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        context.getSharedPreferences("player_progress", Context.MODE_PRIVATE).edit().clear().apply()
        File(context.filesDir, "library.json").parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        cipher.unlockNow()
        MediaLibrary.init(context)
    }

    private fun playerPrefs() = context.getSharedPreferences("player_progress", Context.MODE_PRIVATE)

    private fun putPlayerPos(key: String, pos: Long) { playerPrefs().edit().putLong(key, pos).apply() }

    private fun playerPos(key: String): Long = playerPrefs().getLong(key, 0L)

    private fun flushAndWait() {
        MediaLibrary.flush()
        val f = File(context.filesDir, "library.json")
        var before = if (f.exists()) f.lastModified() else 0L
        var spins = 0
        while (spins < 40) {
            spins++
            Thread.sleep(50L)
            val now = if (f.exists()) f.lastModified() else 0L
            if (now == before) break
            before = now
        }
    }
@Test fun clearProgressAlsoClearsPlayerTableKey() {
        // 第494批 bug1 锁死（单条）：媒体库清进度同删播放器表续播键（手工核算：两表皆无、设置键不动）
        val k = "f:/c494.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k, "片494"))
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "片494", 50000L, null, 100000L)
        putPlayerPos(k, 50000L)
        playerPrefs().edit().putInt("__video_loop__", 1).apply()
        assertTrue(MediaLibrary.clearProgress(k))
        assertNull(MediaLibrary.getProgress(k))
        assertEquals(0L, playerPos(k))
        assertEquals(1, playerPrefs().getInt("__video_loop__", 0))
        // 批量版同口径（手工核算：两条清后播放器键皆删）
        val k2 = "f:/c494b.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k2, "片二494"))
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "片494", 60000L, null, 100000L)
        MediaLibrary.setProgress(k2, MediaLibrary.TYPE_VIDEO, "片二494", 70000L, null, 100000L)
        putPlayerPos(k, 60000L)
        putPlayerPos(k2, 70000L)
        assertEquals(2, MediaLibrary.clearProgressForKeys(listOf(k, k2)))
        assertEquals(0L, playerPos(k))
        assertEquals(0L, playerPos(k2))
        // 移除最近观看同口径（手工核算：删进度后播放器键删）
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "片494", 80000L, null, 100000L)
        putPlayerPos(k, 80000L)
        assertTrue(MediaLibrary.removeRecentWatched(k))
        assertEquals(0L, playerPos(k))
    }

    @Test fun deleteEntryAndPurgeClearsPlayerTableKey() {
        // 第494批 bug1 锁死（删除面）：移出媒体库、完整移除、保险箱彻底删除后播放器键皆无（手工核算）
        val k = "f:/d494.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k, "删片494"))
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "删片494", 40000L, null, 100000L)
        putPlayerPos(k, 40000L)
        assertTrue(MediaLibrary.removeFromLibrary(k))
        assertEquals(0L, playerPos(k))
        val k2 = "f:/d494b.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k2, "删片二494"))
        MediaLibrary.setProgress(k2, MediaLibrary.TYPE_VIDEO, "删片二494", 40000L, null, 100000L)
        putPlayerPos(k2, 40000L)
        assertEquals(1, MediaLibrary.removeEntriesCompletely(listOf(k2)))
        assertEquals(0L, playerPos(k2))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:d494", "秘密删片494"))
        MediaLibrary.setProgress("v:d494", MediaLibrary.TYPE_VIDEO, "秘密删片494", 40000L, null, 100000L)
        putPlayerPos("v:d494", 40000L)
        assertEquals(1, MediaLibrary.purgeVaultKeys(listOf("v:d494")))
        assertEquals(0L, playerPos("v:d494"))
        // 启动自愈：仅播放器表残留的键在 init 后被清（手工核算）
        putPlayerPos("f:/ghost494.mp4", 99999L)
        MediaLibrary.init(context)
        assertEquals(0L, playerPos("f:/ghost494.mp4"))
        assertEquals(1, playerPrefs().getInt("__video_loop__", 0))
    }

    @Test fun renameMigrateCarriesPlayerKey() {
        // 第494批 bug1 锁死（迁移面）：改名后播放器续播跟随新 key、旧键删除（手工核算）
        val oldAbs = "/sdcard/Download/ep494.mp4"
        val newAbs = "/sdcard/Download/ep494-renamed.mp4"
        val oldKey = "f:" + oldAbs
        val newKey = "f:" + newAbs
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, oldKey, "ep494.mp4"))
        MediaLibrary.setProgress(oldKey, MediaLibrary.TYPE_VIDEO, "ep494.mp4", 45000L, null, 90000L)
        putPlayerPos(oldKey, 45000L)
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs, newAbs))
        assertEquals(45000L, playerPos(newKey))
        assertEquals(0L, playerPos(oldKey))
        assertEquals(45000L, MediaLibrary.getProgress(newKey)!!.value)
        // 新键已有值时以新键为准只删旧键（手工核算）
        putPlayerPos(oldKey, 11111L)
        putPlayerPos(newKey, 22222L)
        assertTrue(MediaLibrary.migrateLocalKey(newAbs, "/sdcard/Download/ep494-other.mp4"))
        val otherKey = "f:/sdcard/Download/ep494-other.mp4"
        assertEquals(22222L, playerPos(otherKey))
        assertEquals(0L, playerPos(newKey))
    }

    @Test fun setProgressClampsOutOfBoundsValue() {
        // 第494批 bug2 锁死：已知总量时 value 超总量钳到总量、负值钳 0（手工核算）
        val k = "f:/b494.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k, "越界片494"))
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "越界片494", 150000L, null, 100000L)
        assertEquals(100000L, MediaLibrary.getProgress(k)!!.value)
        assertEquals(100000L, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)[0].valueMs)
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "越界片494", -5000L, null, 100000L)
        assertEquals(0L, MediaLibrary.getProgress(k)!!.value)
        // 未知总量只钳下界、总量保留已知（手工核算：此前已知 100000 不被 0 清零）
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "越界片494", 999999L, null, 0L)
        assertEquals(100000L, MediaLibrary.getProgress(k)!!.value)
        assertEquals(100000L, MediaLibrary.getProgress(k)!!.total)
        // 纯逻辑对账：续播落点钳尾距与残留判定（手工核算：第288/300批口径）
        assertEquals(99000L, AudioPlaybackGuard.clampResumeSeekMs(150000L, 100000L))
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(99000L, 100000L))
        assertEquals(5000L, AudioPlaybackGuard.residualResumeSeekMs(5000L, 0L))
        assertTrue(AudioPlaybackGuard.savedPositionIsCompleted(99000L, 100000L))
    }

    @Test fun backupMergeKeepsProgressOnlyEntry() {
        // 第494批 bug3 锁死：未登记条目的进度行（直接播放未入媒体库的视频）经备份合并后保留（手工核算）
        val k = "f:/only494.mp4"
        MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "仅进度片494", 30000L, null, 60000L)
        val snap494 = MediaLibrary.backupSnapshot()
        assertEquals(1, snap494.progresses.size)
        // 在同一库内往返：导入合并后该进度行仍在（手工核算：键为空串的无效行除外）
        MediaLibrary.importBackupData(snap494)
        assertEquals(30000L, MediaLibrary.getProgress(k)!!.value)
        // 空键进度行被丢弃（手工核算）
        val before494 = MediaLibrary.backupSnapshot()
        val withEmpty494 = LibraryBackupData(
            items = before494.items,
            groups = before494.groups,
            progresses = before494.progresses + MediaProgress(key = "", type = MediaLibrary.TYPE_VIDEO, title = "空键", value = 1L, extra = null, updatedAt = 1L, total = 10L, spentMs = 0L),
            titles = before494.titles,
            dailySpent = before494.dailySpent
        )
        MediaLibrary.importBackupData(withEmpty494)
        assertNull(MediaLibrary.getProgress(""))
        assertEquals(30000L, MediaLibrary.getProgress(k)!!.value)
    }

    @Test fun queueAndResumePureLogicContract() {
        // 选集队列纯逻辑（与第133/320/242批对账，手工核算）
        assertEquals(listOf("a", "b", "c"), VideoQueue.dedup(listOf("a", "", "b", "a", "c", "")))
        // startIndex=2 的元素 a 在去重表 [a,b,c] 中首位置为 0（手工核算）
        assertEquals(0, VideoQueue.restoredStart(listOf("a", "b", "a", "c"), 2))
        assertEquals(2, VideoQueue.restoredStart(listOf("a", "b", "c"), 2))
        assertEquals(2, VideoQueue.nextIndex(1, 3, 1))
        assertEquals(-1, VideoQueue.nextIndex(2, 3, 1))
        assertEquals(-1, VideoQueue.nextIndex(1, 3, 0))
        assertEquals(0, VideoQueue.prevIndex(1, 3))
        assertEquals(-1, VideoQueue.prevIndex(0, 3))
        val removed494 = VideoQueue.removeAt(listOf("a", "b", "c"), 1, 1)
        assertEquals(listOf("a", "c"), removed494.items)
        assertEquals(1, removed494.currentIndex)
        assertEquals("b", removed494.removedItem)
        val moved494 = VideoQueue.moveBy(listOf("a", "b", "c"), 0, 2, -1)
        assertEquals(listOf("a", "c", "b"), moved494.items)
        assertEquals(0, moved494.currentIndex)
        // 连播三态与自动续播判定（手工核算）
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(true, true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(true, false))
        assertEquals(VideoPlayMode.OFF, VideoAutoNext.effectiveMode(false, false))
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 2, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.OFF, 0, 3))
        // 续播提示与播完判定（手工核算：第205/224批口径）
        assertTrue(ResumePrompt.shouldPrompt(5000L, 100000L))
        assertFalse(ResumePrompt.shouldPrompt(5000L, 0L))
        assertFalse(ResumePrompt.shouldPrompt(99500L, 100000L))
        assertEquals(99000L, ResumePrompt.resumePosition(150000L, 100000L))
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(100000L, 100000L, true))
        assertFalse(AudioPlaybackGuard.isCompletedForProgress(99000L, 0L, false))
    }
}
