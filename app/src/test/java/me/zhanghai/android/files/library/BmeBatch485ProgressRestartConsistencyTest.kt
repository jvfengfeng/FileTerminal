package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.reader.ReaderBounds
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch485ProgressRestartConsistencyTest {

    private val testKey = ByteArray(32) { (it * 13 + 7).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 4).toByte() }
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
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce = ByteArray(12) { (it + 6).toByte() }; val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.updateAAD(aad); return nonce + c.doFinal(data, offset, data.size) }
        override fun openChunk(sealed: ByteArray): ByteArray { if (!unlocked.value) throw java.io.IOException("locked"); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12)); c.updateAAD(aad); return c.doFinal(sealed, 12, sealed.size - 12) }
        fun lockNow() { unlocked.value = false }
        fun unlockNow() { unlocked.value = true }
    }

    @After fun tearDown() { VaultMetadataCiphers.cipher = null; VaultMetadataCiphers.onUnlocked = null; VaultMetadataCiphers.onLocked = null }

    private lateinit var context: Context
    private lateinit var file: File
    private lateinit var cipher: TestCipher

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        file = File(context.filesDir, "library.json")
        file.parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        cipher.lockNow()
        MediaLibrary.init(context)
    }

    private fun flushAndWait() {
        assertTrue(MediaLibrary.flush(8000L))
        val deadline = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < deadline) {
            val txt = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            if (txt.contains("metaVersion")) {
                Thread.sleep(150)
                val again = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                if (again == lastStable485(txt, again)) return
            }
            Thread.sleep(100)
        }
    }

    private fun lastStable485(a: String, b: String): String = if (a == b) a else b

    @Test fun videoRecentWatchedSurvivesProcessRestart() {
        // 生产入口：写入四类进度（小说带 extra fraction、漫画、PDF、视频）
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/vid485.mp4", "视频标题485")
        MediaLibrary.setProgress("f:/vid485.mp4", MediaLibrary.TYPE_VIDEO, "视频标题485", 50000L, null, 100000L)
        MediaLibrary.setProgress("f:/nov485.txt", MediaLibrary.TYPE_NOVEL, "小说485", 7L, "0.25", 20L)
        MediaLibrary.setProgress("f:/man485.cbz", MediaLibrary.TYPE_MANGA, "漫画485", 9L, null, 30L)
        MediaLibrary.setProgress("f:/pdf485.pdf", MediaLibrary.TYPE_PDF, "PDF485", 3L, null, 10L)
        val beforeRecent = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, beforeRecent.size)
        assertEquals(50000L, beforeRecent[0].valueMs)
        assertEquals(100000L, beforeRecent[0].totalMs)
        assertEquals(50, beforeRecent[0].percent)
        flushAndWait()
        // 落盘对账：四类进度值与标题在 library.json 中（本地明文允许）
        val text = file.readText(Charsets.UTF_8)
        assertTrue(text.contains("视频标题485"))
        assertTrue(text.contains("0.25"))
        // 模拟进程重启：同进程重 init 完整重载（生产 load 路径）
        MediaLibrary.init(context)
        // 四类进度数值与 extra 经重启不变（手工核算：小说 7/20、漫画 9/30、PDF 3/10、视频 50000/100000）
        assertEquals(7L, MediaLibrary.getProgress("f:/nov485.txt")!!.value)
        assertEquals("0.25", MediaLibrary.getProgress("f:/nov485.txt")!!.extra)
        assertEquals(20L, MediaLibrary.getProgress("f:/nov485.txt")!!.total)
        assertEquals(9L, MediaLibrary.getProgress("f:/man485.cbz")!!.value)
        assertEquals(3L, MediaLibrary.getProgress("f:/pdf485.pdf")!!.value)
        assertEquals(50000L, MediaLibrary.getProgress("f:/vid485.mp4")!!.value)
        // 第485批核心：最近观看由 progress 重建，重启后专区不为空、百分比与进度口径一致
        val afterRecent = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, afterRecent.size)
        assertEquals("视频标题485", afterRecent[0].title)
        assertEquals(50000L, afterRecent[0].valueMs)
        assertEquals(50, afterRecent[0].percent)
        assertFalse(afterRecent[0].watched)
    }

    @Test fun clearProgressAlsoClearsRecentWatchedNoResurrect() {
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/vid485b.mp4", "视频标题485B")
        MediaLibrary.setProgress("f:/vid485b.mp4", MediaLibrary.TYPE_VIDEO, "视频标题485B", 80000L, null, 100000L)
        assertEquals(1, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        // 单条清进度：进度与派生最近观看同清，重启不复活
        assertTrue(MediaLibrary.clearProgress("f:/vid485b.mp4"))
        assertNull(MediaLibrary.getProgress("f:/vid485b.mp4"))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        flushAndWait()
        MediaLibrary.init(context)
        assertNull(MediaLibrary.getProgress("f:/vid485b.mp4"))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        // 批量清进度同口径
        MediaLibrary.setProgress("f:/vid485b.mp4", MediaLibrary.TYPE_VIDEO, "视频标题485B", 10000L, null, 100000L)
        assertEquals(1, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        assertEquals(1, MediaLibrary.clearProgressForKeys(listOf("f:/vid485b.mp4")))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
    }

    @Test fun vaultVideoProgressLockedTitleAndRestart() {
        cipher.unlockNow()
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:vid485", "秘密视频485")
        MediaLibrary.setProgress("v:vid485", MediaLibrary.TYPE_VIDEO, "秘密视频485", 25000L, null, 100000L)
        assertEquals(1, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT).size)
        assertEquals("秘密视频485", MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)[0].title)
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        // 锁定态：派生表标题占位（既有口径）、数值保留；触发落盘后明文不落盘
        assertEquals("保险箱文件", MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)[0].title)
        assertEquals(25000L, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)[0].valueMs)
        assertTrue(MediaLibrary.setFavorite("v:vid485", true))
        flushAndWait()
        assertFalse(file.readText(Charsets.UTF_8).contains("秘密视频485"))
        // 锁定态重启重载：进度标题占位、数值口径不变，最近观看从 progress 重建且不泄露明文
        MediaLibrary.init(context)
        val lockedAfter = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)
        assertEquals(1, lockedAfter.size)
        assertEquals("保险箱文件", lockedAfter[0].title)
        assertEquals(25000L, lockedAfter[0].valueMs)
        assertEquals(25000L, MediaLibrary.getProgress("v:vid485")!!.value)
        // 解锁回填：派生表标题恢复真实（既有 onVaultUnlocked 回填 recentWatched）
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("秘密视频485", MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)[0].title)
    }

    @Test fun importBackupRebuildsRecentWatched() {
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/vid485c.mp4", "视频标题485C现库")
        MediaLibrary.setProgress("f:/vid485c.mp4", MediaLibrary.TYPE_VIDEO, "视频标题485C现库", 90000L, null, 100000L)
        assertEquals(90000L, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)[0].valueMs)
        // 构造导入备份：同 key 进度更新较新（以导入为准的既有口径），派生表须对账为导入值
        val imported = MediaProgress(key = "f:/vid485c.mp4", type = MediaLibrary.TYPE_VIDEO, title = "视频标题485C导入", value = 10000L, extra = null, updatedAt = System.currentTimeMillis() + 60000L, total = 100000L)
        val mergedProbe = LibraryBackupData(items = listOf(MediaItem(key = "f:/vid485c.mp4", type = MediaLibrary.TYPE_VIDEO, title = "视频标题485C导入", addedAt = 1L)), groups = emptyList(), progresses = listOf(imported), titles = mapOf("f:/vid485c.mp4" to "视频标题485C导入"))
        MediaLibrary.importBackupData(mergedProbe)
        val recent = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, recent.size)
        assertEquals(10000L, recent[0].valueMs)
        assertEquals(10000L, MediaLibrary.getProgress("f:/vid485c.mp4")!!.value)
    }

    @Test fun novelRestoreClampAgainstPollutedLong() {
        // 手工核算：正常值 7（共 20 章）-> 7；null -> 0；负值 -> 0；超 Int 大值 4294967297 (=2的32次方+1) 若直 toInt() 回绕为 1，
        // 经新增纯逻辑先钳 Int.MAX 再按章钳 -> 末章 19；普通大值 999（共 20 章）-> 19；章数 0 -> 0
        assertEquals(7, ReaderBounds.novelRestoreChapterIndex(7L, 20))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(null, 20))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(-5L, 20))
        assertEquals(19, ReaderBounds.novelRestoreChapterIndex(4294967297L, 20))
        assertEquals(19, ReaderBounds.novelRestoreChapterIndex(999L, 20))
        assertEquals(0, ReaderBounds.novelRestoreChapterIndex(7L, 0))
    }

    @Test fun backwardProgressNotOverwrittenByOldValue() {
        // 进度倒退（重读从头）：生产入口 setProgress 无条件以新值覆盖（无 max 保护），
        // 重启后读回新小值而非旧大值——以生产口径锁死「倒退不被旧值覆盖」
        MediaLibrary.setProgress("f:/nov485d.txt", MediaLibrary.TYPE_NOVEL, "小说485D", 18L, "0.9", 20L)
        flushAndWait()
        MediaLibrary.setProgress("f:/nov485d.txt", MediaLibrary.TYPE_NOVEL, "小说485D", 0L, "0.0", 20L)
        assertEquals(0L, MediaLibrary.getProgress("f:/nov485d.txt")!!.value)
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(0L, MediaLibrary.getProgress("f:/nov485d.txt")!!.value)
        assertEquals("0.0", MediaLibrary.getProgress("f:/nov485d.txt")!!.extra)
    }
}
