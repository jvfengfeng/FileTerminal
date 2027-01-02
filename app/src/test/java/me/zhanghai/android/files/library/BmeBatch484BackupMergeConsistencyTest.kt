
package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.json.JSONObject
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
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 第484批：媒体库备份导出/导入合并一致性复查（Robolectric JVM）。
 *  全程生产入口：构造媒体库数据 init/addToLibrary/setTags/setNote/importBackupData/
 *  backupSnapshot/toJson/parse/merge/setProgress，含真实落盘 library.json 密文口径对账。
 *  修复前真 bug（本批锁死）：
 *  1) LibraryBackupMerge 对已存在的保险箱 v 条目以导入为准，但导出恒不带标题/标签/备注/封面（脱敏），
 *     导入覆盖会把 tags/note/customCover 清空，且 buildJsonLocked 因空标签清 vaultTagCipher、备注空不刷新，
 *     密文永久丢失；sizeBytes -1 亦覆盖旧大小。
 *  2) LibraryBackupMerge 进度 updatedAt 较新胜出时，保险箱导入进度恒为占位标题「保险箱文件」，直接覆盖现库进度真实标题。
 *  3) importBackupData 从不处理 titles 表：合并后 titles 保持旧表，导入新本地条目的 titles 不落内存表，
 *     保险箱条目标题回填值与新导入进步标题脱节。
 *  其余面已锁死为既有口径：导出不泄露 v 条目标题/备注/标签/封面/titles/进度标题（extra 亦恒 null）；
 *  parse 对损坏/旧版本整包拒绝且不触碰现库（解析在调用方，importBackupData 纯合并后整体替换内存）；
 *  孤儿进度/dailySpent 按合并后条目集过滤丢弃；重复导入幂等（数据不变，仅计数为更新）；本地条目导入覆盖（可清空标签/备注）；分组按 id 并集合并。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch484BackupMergeConsistencyTest {

    private val testKey = ByteArray(32) { (it * 11 + 5).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 3).toByte() }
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
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce = ByteArray(12) { (it + 5).toByte() }; val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.updateAAD(aad); return nonce + c.doFinal(data, offset, data.size) }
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
        cipher.unlockNow()
        MediaLibrary.init(context)
    }

    private fun waitForSave(maxMs: Long = 4000) {
        val deadline = System.currentTimeMillis() + maxMs
        var last = ""
        while (System.currentTimeMillis() < deadline) {
            last = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            if (last.contains("metaVersion")) {
                // 单线程 writer：等文件稳定（连续两次读相同）避免读到半成品
                Thread.sleep(150)
                val again = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                if (again == last) return
            }
            Thread.sleep(100)
        }
    }

    private fun expectRejectParsed(text: String) {
        try { LibraryBackupJson.parse(text); org.junit.Assert.fail("expected rejection") }
        catch (err: IllegalArgumentException) { assertTrue(err.message!!.isNotEmpty()) }
    }

    @Test fun vaultSensitiveFieldsSurviveRoundTripImport() {
        // 现库：保险箱条目带真实标题/标签/备注/封面/大小，本地条目带标签备注
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n1", "秘密小说标题484")
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/local484.txt", "本地标题484")
        assertEquals(1, MediaLibrary.setTags(listOf("v:n1"), listOf("secret484", "keep484")))
        assertTrue(MediaLibrary.setNote("v:n1", "保险箱备注484"))
        assertEquals(1, MediaLibrary.setTags(listOf("f:/local484.txt"), listOf("localtag484")))
        MediaLibrary.setProgress("v:n1", MediaLibrary.TYPE_NOVEL, "秘密小说标题484", 42L, null, 100L)\n        assertTrue(MediaLibrary.setFavorite("v:n1", true))
        val vaultBefore = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n1" }
        assertEquals(listOf("secret484", "keep484"), vaultBefore.tags)
        assertEquals("保险箱备注484", vaultBefore.note)
        // 导出：保险箱明文标题/备注/标签绝不出现；本地标题出现
        val json = LibraryBackupJson.toJson(MediaLibrary.backupSnapshot(), 484L)
        assertFalse(json.contains("秘密小说标题484"))
        assertFalse(json.contains("保险箱备注484"))
        assertFalse(json.contains("secret484"))
        assertFalse(json.contains("keep484"))
        assertFalse(json.contains("保险箱文件"))
        assertTrue(json.contains("本地标题484"))
        assertTrue(json.contains("localtag484"))
        // 解析回读：保险箱条目标签空、备注空、标题占位（脱敏口径）
        val parsed = LibraryBackupJson.parse(json)
        val parsedVault = parsed.items.first { it.key == "v:n1" }
        assertTrue(parsedVault.tags.isEmpty())
        assertEquals("", parsedVault.note)
        // 收藏已在导出前打开（随备份导出，导入后应保留）；敏感字段靠合并保留现库值（导出恒脱敏）
        // 导入备份（同一备份往返）：保险箱条目 tags/note/标题/进度标题必须保留现库值，不被脱敏空值覆盖
        val res = MediaLibrary.importBackupData(parsed)
        assertEquals(0, res.itemsAdded)
        assertEquals(2, res.itemsUpdated)
        val vaultAfter = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n1" }
        assertEquals("秘密小说标题484", vaultAfter.title)
        assertEquals(listOf("secret484", "keep484"), vaultAfter.tags)
        assertEquals("保险箱备注484", vaultAfter.note)
        assertTrue(vaultAfter.favorite)
        val progAfter = MediaLibrary.getProgress("v:n1")
        assertEquals("秘密小说标题484", progAfter!!.title)
        assertEquals(42L, progAfter.value)
        // 重复导入同一备份幂等：数据不变（仅计数为更新）
        val res2 = MediaLibrary.importBackupData(parsed)
        assertEquals(0, res2.itemsAdded)
        val vaultAfter2 = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n1" }
        assertEquals("秘密小说标题484", vaultAfter2.title)
        assertEquals(listOf("secret484", "keep484"), vaultAfter2.tags)
        assertEquals("保险箱备注484", vaultAfter2.note)
        // 落盘仍为密文口径：真实标题/标签/备注明文不落盘，titleEnc/tagsEnc/noteEnc 存在
        MediaLibrary.flush()
        waitForSave()
        val disk = file.readText(Charsets.UTF_8)
        assertFalse(disk.contains("秘密小说标题484"))
        assertFalse(disk.contains("保险箱备注484"))
        assertFalse(disk.contains("secret484"))
        assertTrue(disk.contains("titleEnc"))
        // 上锁再落盘：密文不丢，解锁恢复标签/备注/标题
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        MediaLibrary.setFavorite("v:n1", false)
        MediaLibrary.flush()
        waitForSave()
        val diskLocked = file.readText(Charsets.UTF_8)
        assertFalse(diskLocked.contains("秘密小说标题484"))
        assertFalse(diskLocked.contains("secret484"))
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        val vaultRestored = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n1" }
        assertEquals("秘密小说标题484", vaultRestored.title)
        assertEquals(listOf("secret484", "keep484"), vaultRestored.tags)
        assertEquals("保险箱备注484", vaultRestored.note)
    }

    @Test fun localFieldsOverrideAndTitlesMerge() {
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/a484.txt", "旧标题484")
        MediaLibrary.setTags(listOf("f:/a484.txt"), listOf("old484"))
        assertTrue(MediaLibrary.setNote("f:/a484.txt", "旧备注484"))
        val inc = LibraryBackupData(
            items = listOf(
                MediaItem(key = "f:/a484.txt", type = MediaLibrary.TYPE_NOVEL, title = "新标题484", addedAt = 2L, tags = listOf("new484"), note = "新备注484", spentMs = 100L),
                MediaItem(key = "f:/b484.txt", type = MediaLibrary.TYPE_NOVEL, title = "乙标题484", addedAt = 3L)
            ),
            groups = emptyList(),
            progresses = emptyList(),
            titles = mapOf("f:/a484.txt" to "新标题484", "f:/b484.txt" to "乙标题484", "f:/ghost484.txt" to "幽灵484")
        )
        val res = MediaLibrary.importBackupData(inc)
        assertEquals(1, res.itemsAdded)
        assertEquals(1, res.itemsUpdated)
        val a = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == "f:/a484.txt" }
        assertEquals("新标题484", a.title)
        assertEquals(listOf("new484"), a.tags)
        assertEquals("新备注484", a.note)
        assertEquals(100L, a.spentMs)
        // titles 表同步合并：新条目标题可经 titleOf 读到，幽灵 key 标题被过滤（无条目不保留）
        assertEquals("乙标题484", MediaLibrary.titleOf("f:/b484.txt"))
        // 本地清空回归：导入空标签/空备注可清空（覆盖口径不被保险箱保留逻辑误伤）
        val incClear = LibraryBackupData(
            items = listOf(MediaItem(key = "f:/a484.txt", type = MediaLibrary.TYPE_NOVEL, title = "新标题484", addedAt = 2L)),
            groups = emptyList(), progresses = emptyList(), titles = mapOf("f:/a484.txt" to "新标题484")
        )
        MediaLibrary.importBackupData(incClear)
        val a2 = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == "f:/a484.txt" }
        assertTrue(a2.tags.isEmpty())
        assertEquals("", a2.note)
    }

    @Test fun damagedAndOldVersionRejectedWithoutTouchingLibrary() {
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/keep484.txt", "保留标题484")
        val beforeItems = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.key }.toSet()
        expectRejectParsed("{broken json")
        expectRejectParsed(JSONObject().put("app", "FileTerminal").put("backupVersion", 99).put("items", org.json.JSONArray()).toString())
        expectRejectParsed(JSONObject().put("app", "OtherApp").put("backupVersion", 1).put("items", org.json.JSONArray()).toString())
        expectRejectParsed(JSONObject().put("app", "FileTerminal").put("backupVersion", 1).toString())
        // 条目字段类型错误整包拒绝（字符串冒充数字）
        expectRejectParsed(JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", org.json.JSONArray().put(JSONObject().put("key", "f:/x484.txt").put("type", "novel").put("rating", "five"))).toString())
        val afterItems = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.key }.toSet()
        assertEquals(beforeItems, afterItems)
        assertEquals("保留标题484", MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).first { it.key == "f:/keep484.txt" }.title)
    }

    @Test fun orphanProgressAndDailyDroppedOnImport() {
        // 纯合并口径：无条目进度与按日时长被丢弃，不复活已删条目
        val cur = LibraryBackupData(
            items = listOf(MediaItem(key = "f:/stay484.txt", type = MediaLibrary.TYPE_NOVEL, title = "留", addedAt = 1L)),
            groups = emptyList(),
            progresses = listOf(MediaProgress(key = "f:/stay484.txt", type = MediaLibrary.TYPE_NOVEL, title = "留", value = 1L, extra = null, updatedAt = 10L, total = 10L)),
            dailySpent = mapOf("f:/stay484.txt" to mapOf("2027-01-01" to 1000L))
        )
        val inc = LibraryBackupData(
            items = emptyList(),
            groups = emptyList(),
            progresses = listOf(MediaProgress(key = "f:/gone484.txt", type = MediaLibrary.TYPE_NOVEL, title = "走", value = 9L, extra = null, updatedAt = 99L, total = 10L)),
            dailySpent = mapOf("f:/gone484.txt" to mapOf("2027-01-01" to 9999L), "f:/stay484.txt" to mapOf("2027-01-02" to 500L))
        )
        val m = LibraryBackupMerge.merge(cur, inc)
        assertEquals(1, m.progresses.size)
        assertEquals("f:/stay484.txt", m.progresses[0].key)
        assertEquals(null, m.dailySpent["f:/gone484.txt"])
        assertEquals(500L, m.dailySpent["f:/stay484.txt"]?.get("2027-01-02"))
        assertEquals(1000L, m.dailySpent["f:/stay484.txt"]?.get("2027-01-01"))
        // 分组并集合并：同 id 分组取并集并过滤无条目 key；新增分组只留有条目 key
        val curG = LibraryBackupData(
            items = cur.items,
            groups = listOf(LibraryBackupGroup(MediaGroup("g484", MediaLibrary.TYPE_NOVEL, "组484", 1L, MediaLibrary.SCOPE_LOCAL), listOf("f:/stay484.txt"))),
            progresses = emptyList()
        )
        val incG = LibraryBackupData(
            items = listOf(MediaItem(key = "f:/new484.txt", type = MediaLibrary.TYPE_NOVEL, title = "新", addedAt = 1L)),
            groups = listOf(
                LibraryBackupGroup(MediaGroup("g484", MediaLibrary.TYPE_NOVEL, "组484", 1L, MediaLibrary.SCOPE_LOCAL), listOf("f:/new484.txt", "f:/ghost484.txt")),
                LibraryBackupGroup(MediaGroup("gnew484", MediaLibrary.TYPE_NOVEL, "新组484", 1L, MediaLibrary.SCOPE_LOCAL), listOf("f:/ghost484.txt"))
            ),
            progresses = emptyList()
        )
        val mg = LibraryBackupMerge.merge(curG, incG)
        val mergedG = mg.groups.first { it.group.id == "g484" }
        assertEquals(setOf("f:/stay484.txt", "f:/new484.txt"), mergedG.itemKeys.toSet())
        val addedG = mg.groups.first { it.group.id == "gnew484" }
        assertEquals(emptyList<String>(), addedG.itemKeys)
        assertEquals(1, mg.result.groupsAdded)
    }
}
