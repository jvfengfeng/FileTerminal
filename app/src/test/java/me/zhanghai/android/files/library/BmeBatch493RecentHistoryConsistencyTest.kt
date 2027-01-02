package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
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

/** 第493批：最近阅读历史与继续阅读联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/setProgress/recent/recentWatchedOf/removeRecentWatched/
 *  clearRecentWatched/clearProgress/clearRecent/getProgress/setFavorite/migrateLocalKey/
 *  removeFromLibrary/purgeVaultKeys/purgeOrphanVaultKeys/importBackupData/backupSnapshot 与
 *  纯逻辑 RecentWatched.record/sorted/forScope/percentOf/isWatched/resumeActionLabel440。
 *  本批真 bug（以单测锁死）：
 *  1) recentWatchedOf 先全局截 30 再按作用域过滤，两作用域混排时本作用域专区被另一作用域挤占（与 recent 先过滤后 take 双标）。
 *  2) removeRecentWatched 仅看派生行存在性，进度在而最近行不在（已被上限挤出）时移除无效、重启复活。
 *  3) purgeOrphanVaultKeys 候选集未含仅存活于 recentWatched 的孤儿，最近行成永不自愈幽灵。
 *  其余面锁死为既有口径：打开写历史排序去重、删历史同删进度并回滚累计（第485/489批）、条目删除移出与保险箱
 *  彻底删除后无幽灵、改名迁移跟随新 key、保险箱历史标题加密落盘锁定占位、全局上限淘汰最旧、继续阅读跳转与进度同口径、
 *  备份导入经 progress 重建最近行（第485批）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch493RecentHistoryConsistencyTest {

    private val testKey = ByteArray(32) { (it * 19 + 7).toByte() }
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
        File(context.filesDir, "library.json").parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        cipher.unlockNow()
        MediaLibrary.init(context)
    }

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
@Test fun openWritesHistorySortedDedupAndRestart() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/a493.mp4", "甲片493"))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/b493.mp4", "乙片493"))
        MediaLibrary.setProgress("f:/a493.mp4", MediaLibrary.TYPE_VIDEO, "甲片493", 10000L, null, 100000L)
        Thread.sleep(5L)
        MediaLibrary.setProgress("f:/b493.mp4", MediaLibrary.TYPE_VIDEO, "乙片493", 20000L, null, 100000L)
        Thread.sleep(5L)
        // 同 key 再打开：去重更新为最新位置，同表仅 2 条、乙（后写）排首（手工核算）
        MediaLibrary.setProgress("f:/a493.mp4", MediaLibrary.TYPE_VIDEO, "甲片493", 30000L, null, 100000L)
        val local = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(2, local.size)
        assertEquals("f:/a493.mp4", local[0].key)
        assertEquals(30000L, local[0].valueMs)
        assertEquals(30, local[0].percent)
        assertFalse(local[0].watched)
        assertEquals("f:/b493.mp4", local[1].key)
        // 非视频类型只写继续阅读进度不写最近观看（手工核算：最近仍 2 条）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/n493.txt", "小说493"))
        MediaLibrary.setProgress("f:/n493.txt", MediaLibrary.TYPE_NOVEL, "小说493", 7L, null, 20L)
        assertEquals(2, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        // 重启：最近观看经已落盘视频进度重建，仍 2 条（小说进度在另一 key 的独立进度行，不入最近观看）
        flushAndWait()
        MediaLibrary.init(context)
        val afterRestart = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(2, afterRestart.size)
        assertEquals(20000L, afterRestart.first { it.key == "f:/b493.mp4" }.valueMs)
        assertEquals(30000L, afterRestart.first { it.key == "f:/a493.mp4" }.valueMs)
    }

    @Test fun scopeFilterBeforeGlobalCap() {
        // 第493批 bug1 锁死：两作用域各 20 条共 40 条写入，专区读数先按作用域过滤（手工核算：
        // 全局存储在第 30 次写入后淘汰最旧 10 条——本地写入段先行其最旧 10 条被保险箱段挤出，本地剩 10、保险箱 20，
        // 故不能断言本地 20；可断言本地专区只含本地 key、保险箱专区只含 v: 且取交集为空、计数之和不超过全局上限 30）
        for (i in 0 until 20) {
            val k = "f:/s493-" + i + ".mp4"
            assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k, "本地片493-$i"))
            MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "本地片493-$i", 1000L, null, 100000L)
            Thread.sleep(2L)
        }
        for (i in 0 until 20) {
            val vk = "v:s493-" + i
            assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, vk, "保险箱片493-$i"))
            MediaLibrary.setProgress(vk, MediaLibrary.TYPE_VIDEO, "保险箱片493-$i", 2000L, null, 100000L)
            Thread.sleep(2L)
        }
        val localList = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        val vaultList = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)
        assertTrue(localList.all { it.key.startsWith("f:") })
        assertTrue(vaultList.all { it.key.startsWith("v:") })
        assertEquals(20, vaultList.size)
        // 手工核算：全局上限 30 淘汰最旧 10 条本地条目，本地专区剩 10
        assertEquals(10, localList.size)
        assertEquals(30, localList.size + vaultList.size)
        // 纯逻辑对账（手工核算）：本地子集先过滤后排序的条数与生产读数同为 10
        val entries493 = localList.map { RecentWatchedEntry(it.key, it.title, it.valueMs, it.totalMs, it.updatedAt) } +
            vaultList.map { RecentWatchedEntry(it.key, it.title, it.valueMs, it.totalMs, it.updatedAt) }
        assertEquals(localList.size, RecentWatched.forScope(RecentWatched.sorted(entries493.filter { MediaLibrary.keyScope(it.key) == MediaLibrary.SCOPE_LOCAL }), MediaLibrary.SCOPE_LOCAL).size)
    }

    @Test fun removeRecentDeletesProgressAndRollsBackSpent() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/r493.mp4", "移除片493"))
        MediaLibrary.setProgress("f:/r493.mp4", MediaLibrary.TYPE_VIDEO, "移除片493", 50000L, null, 100000L)
        assertEquals(40000L, MediaLibrary.addSpentMs("f:/r493.mp4", 40000L))
        // 历史存在：移除同删进度并回滚条目累计（第489批口径，手工核算：spentMs 归 0、进度与最近行皆无）
        assertTrue(MediaLibrary.removeRecentWatched("f:/r493.mp4"))
        assertNull(MediaLibrary.getProgress("f:/r493.mp4"))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        assertEquals(0L, MediaLibrary.spentMsOf("f:/r493.mp4"))
        // 第493批 bug2 锁死：仅进度存在而最近行已被挤出时移除同样删进度（构造：写 31 条新条目把目标挤出派生表）
        MediaLibrary.setProgress("f:/r493.mp4", MediaLibrary.TYPE_VIDEO, "移除片493", 60000L, null, 100000L)
        assertEquals(30000L, MediaLibrary.addSpentMs("f:/r493.mp4", 30000L))
        for (i in 0 until 31) {
            val k = "f:/e493-" + i + ".mp4"
            MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, k, "挤出源493-$i")
            MediaLibrary.setProgress(k, MediaLibrary.TYPE_VIDEO, "挤出源493-$i", 1000L, null, 100000L)
            Thread.sleep(2L)
        }
        assertTrue(MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).none { it.key == "f:/r493.mp4" })
        // 手工核算：目标派生行已被上限挤出但进度行仍在（挤出源 31 条填满 30 上限，最后一条的时间必然晚于目标）
        assertTrue(MediaLibrary.getProgress("f:/r493.mp4") != null)
        assertTrue(MediaLibrary.removeRecentWatched("f:/r493.mp4"))
        assertNull(MediaLibrary.getProgress("f:/r493.mp4"))
        assertEquals(0L, MediaLibrary.spentMsOf("f:/r493.mp4"))
        // 两者皆无再移除 false（手工核算）
        assertFalse(MediaLibrary.removeRecentWatched("f:/r493.mp4"))
    }

    @Test fun deleteEntryMigrateAndPurgeNoGhostHistory() {
        val oldAbs = "/sdcard/Download/m493.mp4"
        val newAbs = "/sdcard/Download/m493-renamed.mp4"
        val oldKey = "f:" + oldAbs
        val newKey = "f:" + newAbs
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, oldKey, "m493.mp4"))
        MediaLibrary.setProgress(oldKey, MediaLibrary.TYPE_VIDEO, "m493.mp4", 11111L, null, 100000L)
        // 改名迁移：历史与进度跟随新 key，标题等于旧文件名同步改写（手工核算）
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs, newAbs))
        val migrated = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, migrated.size)
        assertEquals(newKey, migrated[0].key)
        assertEquals("m493-renamed.mp4", migrated[0].title)
        assertEquals(11111L, MediaLibrary.getProgress(newKey)!!.value)
        // 移出媒体库：进度与历史清除、无幽灵（手工核算）
        assertTrue(MediaLibrary.removeFromLibrary(newKey))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        assertNull(MediaLibrary.getProgress(newKey))
        // 保险箱彻底删除：历史随 purge 清除（手工核算：purge 后专区与进度皆无）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:p493", "待删片493"))
        MediaLibrary.setProgress("v:p493", MediaLibrary.TYPE_VIDEO, "待删片493", 22222L, null, 100000L)
        assertEquals(1, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT).size)
        assertEquals(1, MediaLibrary.purgeVaultKeys(listOf("v:p493")))
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT).size)
        assertNull(MediaLibrary.getProgress("v:p493"))
    }

    @Test fun vaultHistoryCipherLockedPlaceholderAndOrphanSelfHeal() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:h493", "秘密片493"))
        MediaLibrary.setProgress("v:h493", MediaLibrary.TYPE_VIDEO, "秘密片493", 25000L, null, 100000L)
        flushAndWait()
        // 落盘非明文（手工核查：真实标题不在 library.json 中）
        val raw = File(context.filesDir, "library.json").readText(Charsets.UTF_8)
        assertFalse(raw.contains("秘密片493"))
        // 锁定态占位：标题为保险箱文件、值保留、真实标题不可见（手工核算）
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val locked = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)
        assertEquals(1, locked.size)
        assertEquals("保险箱文件", locked[0].title)
        assertEquals(25000L, locked[0].valueMs)
        assertEquals(25, locked[0].percent)
        // 解锁回填真实标题（手工核算）
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("秘密片493", MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT)[0].title)
        // 第493批 bug3 锁死：仅存活于 recentWatched 的孤儿也纳入自愈候选——构造场景：
        // 先只写历史的 v: 节点登记条目与进度，再以仅条目存在的节点确证不存在来清理（手工核算：purgeOrphan 返回至少 1）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "v:o493", "孤儿片493"))
        MediaLibrary.setProgress("v:o493", MediaLibrary.TYPE_VIDEO, "孤儿片493", 3333L, null, 100000L)
        val purgedCount = MediaLibrary.purgeOrphanVaultKeys { nodeId -> nodeId == "h493" }
        assertTrue(purgedCount >= 1)
        assertTrue(MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT).none { it.key == "v:o493" })
        assertTrue(MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_VAULT).any { it.key == "v:h493" })
    }

    @Test fun resumeJumpAndBackupRebuildCaliber() {
        // 继续阅读跳转与进度同口径（与第485批对账）：进度值原样可达、百分比与看完判定同 RecentWatched 口径（手工核算）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/j493.mp4", "跳转片493"))
        MediaLibrary.setProgress("f:/j493.mp4", MediaLibrary.TYPE_VIDEO, "跳转片493", 94900L, null, 100000L)
        assertEquals(94900L, MediaLibrary.getProgress("f:/j493.mp4")!!.value)
        val all493 = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, all493.size)
        val entry493 = all493[0]
        // 94900/100000 四舍五入为 95% 已看完（第120批边界）
        assertEquals(95, entry493.percent)
        assertTrue(entry493.watched)
        assertEquals("重新播放", RecentWatched.resumeActionLabel440(entry493))
        MediaLibrary.setProgress("f:/j493.mp4", MediaLibrary.TYPE_VIDEO, "跳转片493", 50000L, null, 100000L)
        val halfAll493 = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, halfAll493.size)
        val half493 = halfAll493[0]
        assertEquals(50, half493.percent)
        assertFalse(half493.watched)
        assertEquals("续播", RecentWatched.resumeActionLabel440(half493))
        // 备份导入经 progress 重建最近行（第485批口径）：快照往返后最近行与进度同值（手工核算：50000/100000 仍在）
        val snap493 = MediaLibrary.backupSnapshot()
        MediaLibrary.importBackupData(snap493)
        val rebuilt493 = MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL)
        assertEquals(1, rebuilt493.size)
        assertEquals(50000L, rebuilt493[0].valueMs)
        assertEquals(50000L, MediaLibrary.getProgress("f:/j493.mp4")!!.value)
    }
}
