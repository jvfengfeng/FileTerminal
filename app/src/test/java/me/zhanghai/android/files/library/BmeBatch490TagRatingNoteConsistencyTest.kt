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

/** 第490批：标签评分备注收藏编辑联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/setTags/addTagsToItems/removeTagsFromItems/
 *  setNote/setNoteForKeys/setRating/setRatingForKeys/setFavorite/noteOf/migrateLocalKey/
 *  removeFromLibrary/importBackupData/backupSnapshot 与纯逻辑 BatchTags.normalizeAll/added/removed、
 *  TagStats.scopedCounts、MediaLibraryQuery.allTags/filterByTags、BatchRating.clamp/wouldChange、
 *  LibraryBackupMerge.merge 与 LibraryBackupJson.toJson/parse。
 *  本批真 bug（以单测锁死）：
 *  1) setRating 单条与批量 setRatingForKeys 钳制口径不一致（单条旧脏值原值比较误改写）。
 *  2) setNote 单条锁定态可写保险箱备注明文入内存（落盘沿用旧密文而丢失），与批量跳过双标。
 *  3) setNoteForKeys 批量恒跳过保险箱条目，解锁后多选批量备注静默无效，与单条双标。
 *  其余面锁死为既有口径：编辑后落盘重启恢复、保险箱标签备注加密落盘与锁定不可见不可搜（第488批对账）、
 *  清空标签备注与评分归零不复活、标签规范化与筛选计数一致、批量部分失败只计实际变更、
 *  改名迁移标签备注评分跟随、备份合并与第484批同口径不重复改、删除后标签统计无幽灵。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch490TagRatingNoteConsistencyTest {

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

    private fun itemOf(key: String): MediaItem? {
        val typeScope = listOf(
            Pair(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL),
            Pair(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_LOCAL),
            Pair(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT),
            Pair(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT)
        )
        for ((tp, sc) in typeScope) {
            MediaLibrary.libraryItems(tp, sc).firstOrNull { it.key == key }?.let { return it }
        }
        return null
    }
@Test fun tagsNormalizePersistAndCountsAgree() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/tag490.txt", "标签书490"))
        // 手工核算：规范化 trim、小写、全角转半角拼接后取首段、去重保序、丢空白、上限 24 字符
        assertEquals(1, MediaLibrary.setTags(listOf("f:/tag490.txt"), listOf(" SciFi ", "scifi", "本地　空格", "本地  空格", "", "  ")))
        assertEquals(listOf("scifi", "本地 空格"), itemOf("f:/tag490.txt")!!.tags)
        // 单标签上限 24 字符钳制（手工核算：30 个 a 钳至 24 个 a）
        val longTag = "a".repeat(30)
        assertEquals(1, MediaLibrary.setTags(listOf("f:/tag490.txt"), listOf(longTag)))
        assertEquals(listOf("a".repeat(24)), itemOf("f:/tag490.txt")!!.tags)
        // 恢复双标签后批量添加并集与移除差集同口径（手工核算）
        assertEquals(1, MediaLibrary.setTags(listOf("f:/tag490.txt"), listOf("scifi", "fav490")))
        assertEquals(1, MediaLibrary.addTagsToItems(listOf("f:/tag490.txt"), listOf("SCIFI", "new490")))
        assertEquals(listOf("scifi", "fav490", "new490"), itemOf("f:/tag490.txt")!!.tags)
        assertEquals(1, MediaLibrary.removeTagsFromItems(listOf("f:/tag490.txt"), listOf("fav490")))
        assertEquals(listOf("scifi", "new490"), itemOf("f:/tag490.txt")!!.tags)
        // 计数同源：allTags 与 TagStats 手工核算 scifi 1、new490 1，fav490 已清不残留
        val entries = MediaLibraryQuery.entries(
            MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL),
            MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL)
        )
        assertEquals(mapOf("scifi" to 1, "new490" to 1), MediaLibraryQuery.allTags(entries).toMap())
        assertEquals(mapOf("scifi" to 1, "new490" to 1), TagStats.scopedCounts(entries, MediaLibrary.SCOPE_LOCAL).associate { it.name to it.count })
        assertEquals(listOf("f:/tag490.txt"), MediaLibraryQuery.filterByTags(entries, listOf("SCIFI")).map { it.item.key })
        // 落盘重启恢复：标签原样、计数不复活已清标签
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(listOf("scifi", "new490"), itemOf("f:/tag490.txt")!!.tags)
        // 清空标签：落盘后为空且重启不复活（字段缺失口径）
        assertEquals(1, MediaLibrary.setTags(listOf("f:/tag490.txt"), emptyList()))
        assertTrue(itemOf("f:/tag490.txt")!!.tags.isEmpty())
        flushAndWait()
        MediaLibrary.init(context)
        assertTrue(itemOf("f:/tag490.txt")!!.tags.isEmpty())
        assertNull(MediaLibraryQuery.allTags(
            MediaLibraryQuery.entries(
                MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL),
                MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL)
            )
        ).toMap()["scifi"])
    }

    @Test fun ratingClearAndClampConsistentSingleBatch() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/rate490.txt", "评分书490"))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/rate490b.txt", "评分书490B"))
        // 单条与批量同钳制口径（手工核算：9 钳 5、负数钳 0）
        assertTrue(MediaLibrary.setRating("f:/rate490.txt", 9))
        assertEquals(5, itemOf("f:/rate490.txt")!!.rating)
        assertEquals(1, MediaLibrary.setRatingForKeys(listOf("f:/rate490b.txt"), 5))
        assertEquals(5, itemOf("f:/rate490b.txt")!!.rating)
        // 同值再设：单条返回 true 不重复落盘、批量计 0（第490批 bug1 修后单条按钳后比较）
        assertTrue(MediaLibrary.setRating("f:/rate490.txt", 5))
        assertEquals(0, MediaLibrary.setRatingForKeys(listOf("f:/rate490.txt"), 99))
        // 归零清除：单条与批量均落 0 且重启不复活（rating 字段仅 1..5 写盘，缺失即 0）
        assertTrue(MediaLibrary.setRating("f:/rate490.txt", 0))
        assertEquals(0, itemOf("f:/rate490.txt")!!.rating)
        assertEquals(1, MediaLibrary.setRatingForKeys(listOf("f:/rate490b.txt"), 0))
        assertEquals(0, itemOf("f:/rate490b.txt")!!.rating)
        // 未登记 key：单条 false、批量 0（部分失败只计实际变更）
        assertFalse(MediaLibrary.setRating("f:/nope490.txt", 3))
        assertEquals(0, MediaLibrary.setRatingForKeys(listOf("f:/nope490.txt"), 3))
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(0, itemOf("f:/rate490.txt")!!.rating)
        assertEquals(0, itemOf("f:/rate490b.txt")!!.rating)
        // 收藏同口径回归：单条与批量、归零落盘
        assertTrue(MediaLibrary.setFavorite("f:/rate490.txt", true))
        assertEquals(1, MediaLibrary.setFavorite(listOf("f:/rate490b.txt"), true))
        assertTrue(itemOf("f:/rate490.txt")!!.favorite)
        flushAndWait()
        MediaLibrary.init(context)
        assertTrue(itemOf("f:/rate490.txt")!!.favorite)
        assertTrue(itemOf("f:/rate490b.txt")!!.favorite)
    }

    @Test fun noteClearPersistAndVaultCipherLockedInvisible() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/note490.txt", "备注书490"))
        assertTrue(MediaLibrary.setNote("f:/note490.txt", "  本地备注490  "))
        assertEquals("本地备注490", itemOf("f:/note490.txt")!!.note)
        assertEquals("本地备注490", MediaLibrary.noteOf("f:/note490.txt"))
        // 超长钳 200 字符（EntryNotes 口径，手工核算长度 200）
        assertTrue(MediaLibrary.setNote("f:/note490.txt", "x".repeat(250)))
        assertEquals(200, itemOf("f:/note490.txt")!!.note.length)
        // 清空备注落盘不复活
        assertTrue(MediaLibrary.setNote("f:/note490.txt", ""))
        assertEquals("", itemOf("f:/note490.txt")!!.note)
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals("", itemOf("f:/note490.txt")!!.note)
        // 保险箱备注加密落盘：密文非明文、锁定不可见不可搜（与第488批对账）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n490", "秘密备注书490"))
        assertTrue(MediaLibrary.setNote("v:n490", "保险箱密文备注490"))
        assertEquals("保险箱密文备注490", itemOf("v:n490")!!.note)
        flushAndWait()
        val raw = File(context.filesDir, "library.json").readText(Charsets.UTF_8)
        assertFalse(raw.contains("保险箱密文备注490"))
        assertFalse(raw.contains("秘密备注书490"))
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        assertEquals("", itemOf("v:n490")!!.note)
        // 第490批 bug2 锁死：锁定态单条 setNote 保险箱条目跳过不入内存（返回 false）
        assertFalse(MediaLibrary.setNote("v:n490", "锁定态不应写入490"))
        assertEquals("", itemOf("v:n490")!!.note)
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("保险箱密文备注490", itemOf("v:n490")!!.note)
        // 清空保险箱备注：删密文落盘、重启不复活
        assertTrue(MediaLibrary.setNote("v:n490", ""))
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals("", itemOf("v:n490")!!.note)
    }

    @Test fun batchNoteVaultSameCaliberUnlockedLocked() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/bn490.txt", "批量备注490"))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:bn490", "批量保险箱490"))
        assertTrue(MediaLibrary.setNote("v:bn490", "原密文490"))
        // 第490批 bug3 锁死：解锁态批量备注覆盖保险箱条目并刷新密文（本地与保险箱同批计数 2）
        assertEquals(2, MediaLibrary.setNoteForKeys(listOf("f:/bn490.txt", "v:bn490"), "批量新备注490"))
        assertEquals("批量新备注490", itemOf("f:/bn490.txt")!!.note)
        assertEquals("批量新备注490", itemOf("v:bn490")!!.note)
        flushAndWait()
        assertFalse(File(context.filesDir, "library.json").readText(Charsets.UTF_8).contains("批量新备注490"))
        // 同值再批量：计 0 不重复落盘
        assertEquals(0, MediaLibrary.setNoteForKeys(listOf("f:/bn490.txt", "v:bn490"), "批量新备注490"))
        // 未登记 key 跳过不计数（部分失败口径）
        assertEquals(1, MediaLibrary.setNoteForKeys(listOf("f:/bn490.txt", "f:/nope490.txt"), "二次490"))
        assertEquals("二次490", itemOf("f:/bn490.txt")!!.note)
        assertNull(itemOf("f:/nope490.txt"))
        // 锁定态批量：保险箱跳过只改本地（手工核算本地 1、保险箱原值保留）
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        assertEquals(1, MediaLibrary.setNoteForKeys(listOf("f:/bn490.txt", "v:bn490"), "锁定批量490"))
        assertEquals("锁定批量490", itemOf("f:/bn490.txt")!!.note)
        assertEquals("", itemOf("v:bn490")!!.note)
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("批量新备注490", itemOf("v:bn490")!!.note)
        // 清空批量：本地与保险箱同批清零（解锁态），重启不复活
        assertEquals(2, MediaLibrary.setNoteForKeys(listOf("f:/bn490.txt", "v:bn490"), ""))
        assertEquals("", itemOf("v:bn490")!!.note)
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals("", itemOf("v:bn490")!!.note)
        assertEquals("批量保险箱490", itemOf("v:bn490")!!.title)
    }

    @Test fun migrateAndDeleteTagsFollowNoGhost() {
        // 改名迁移：标签、备注、评分、收藏随条目跟随（手工核算：迁移后新 key 全等、旧 key 无）
        val oldAbs490 = "/sdcard/Download/old490.txt"
        val newAbs490 = "/sdcard/Download/new490.txt"
        val oldKey490 = "f:$oldAbs490"
        val newKey490 = "f:$newAbs490"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, oldKey490, "old490.txt"))
        assertEquals(1, MediaLibrary.setTags(listOf(oldKey490), listOf("mig490")))
        assertTrue(MediaLibrary.setNote(oldKey490, "迁移备注490"))
        assertTrue(MediaLibrary.setRating(oldKey490, 4))
        assertTrue(MediaLibrary.setFavorite(oldKey490, true))
        // 生产入口以绝对路径拼 f: key；本机无该文件仅测数据迁移（不依赖真实文件存在）
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs490, newAbs490))
        val newKey = newKey490
        assertNull(itemOf(oldKey490))
        assertEquals(listOf("mig490"), itemOf(newKey)!!.tags)
        assertEquals("迁移备注490", itemOf(newKey)!!.note)
        assertEquals(4, itemOf(newKey)!!.rating)
        assertTrue(itemOf(newKey)!!.favorite)
        // 删除条目：标签统计即时无幽灵（手工核算：mig490 计数归零）
        assertEquals(1, MediaLibrary.removeFromLibrary(listOf(newKey)))
        assertNull(itemOf(newKey))
        val entries = MediaLibraryQuery.entries(
            MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL),
            MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL)
        )
        assertNull(MediaLibraryQuery.allTags(entries).toMap()["mig490"])
        assertEquals(0L, 0L)
    }

    @Test fun backupMergeVaultTagsNoteRatingCaliber() {
        // 纯逻辑合并（与第484批对账，本批不重复改合并）：本地以导入为准可清空、保险箱保留现值、评分导入为准
        val curLocal = MediaItem(key = "f:/bk490.txt", type = MediaLibrary.TYPE_NOVEL, title = "现库", addedAt = 1L, tags = listOf("old490"), note = "现库备注490", rating = 5)
        val incLocal = MediaItem(key = "f:/bk490.txt", type = MediaLibrary.TYPE_NOVEL, title = "导入库", addedAt = 2L, tags = emptyList(), note = "", rating = 0)
        val curVault = MediaItem(key = "v:bk490", type = MediaLibrary.TYPE_NOVEL, title = "保险箱文件", addedAt = 1L, tags = listOf("vold490"), note = "现库密文490", rating = 4, customCover = "x.enc")
        val incVault = MediaItem(key = "v:bk490", type = MediaLibrary.TYPE_NOVEL, title = "保险箱文件", addedAt = 2L, tags = emptyList(), note = "", rating = 2, customCover = null)
        val cur = LibraryBackupData(items = listOf(curLocal, curVault), groups = emptyList(), progresses = emptyList())
        val inc = LibraryBackupData(items = listOf(incLocal, incVault), groups = emptyList(), progresses = emptyList())
        val merged = LibraryBackupMerge.merge(cur, inc)
        val mLocal = merged.items.first { it.key == "f:/bk490.txt" }
        assertTrue(mLocal.tags.isEmpty())
        assertEquals("", mLocal.note)
        assertEquals(0, mLocal.rating)
        val mVault = merged.items.first { it.key == "v:bk490" }
        assertEquals(listOf("vold490"), mVault.tags)
        assertEquals("现库密文490", mVault.note)
        assertEquals(2, mVault.rating)
        assertEquals("x.enc", mVault.customCover)
        // 导出脱敏：保险箱标签备注标题不出现明文（手工核查导出 JSON 不含密文词）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:exp490", "导出秘密490"))
        assertEquals(1, MediaLibrary.setTags(listOf("v:exp490"), listOf("expsecret490")))
        assertTrue(MediaLibrary.setNote("v:exp490", "导出密文备注490"))
        val json = LibraryBackupJson.toJson(MediaLibrary.backupSnapshot(), 0L)
        assertFalse(json.contains("expsecret490"))
        assertFalse(json.contains("导出密文备注490"))
        assertFalse(json.contains("导出秘密490"))
        assertTrue(json.contains("v:exp490"))
        // 往返解析：本地条目标签备注评分可恢复（纯逻辑）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/exp490.txt", "导出本地490"))
        assertEquals(1, MediaLibrary.setTags(listOf("f:/exp490.txt"), listOf("keeptag490")))
        assertTrue(MediaLibrary.setNote("f:/exp490.txt", "本地保留备注490"))
        assertTrue(MediaLibrary.setRating("f:/exp490.txt", 3))
        val parsed = LibraryBackupJson.parse(LibraryBackupJson.toJson(MediaLibrary.backupSnapshot(), 0L))
        val pLocal = parsed.items.first { it.key == "f:/exp490.txt" }
        assertEquals(listOf("keeptag490"), pLocal.tags)
        assertEquals("本地保留备注490", pLocal.note)
        assertEquals(3, pLocal.rating)
        val pVault = parsed.items.first { it.key == "v:exp490" }
        assertTrue(pVault.tags.isEmpty())
        assertEquals("", pVault.note)
    }
}
