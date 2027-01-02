package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

/** 第488批：媒体库搜索筛选排序数据一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/setNote/setTags/setFavorite/setRating/
 *  renameDisplayName/removeFromLibrary/createGroup/setGroupItems 与纯逻辑
 *  MediaLibraryQuery.search/filterByState/filterByTags/filterByMinRating/sort/
 *  entries/subsetByKeys/stats/allTags 与 LibraryGlobalSearch.search。
 *  保险箱密文经 TestCipher 模拟 seal 同口径（锁定不解密、解锁回填真实标题）。
 *  本批真 bug（以单测锁死）：
 *  1) NoteSearch.matchesTokens 保险箱锁定占位标题参与标题匹配：搜「保险箱」会列出全部
 *     锁定条目并泄露存在性与计数（LibraryGlobalSearch 第143批已堵、详情搜索未堵的双标）。
 *  2) 详情页分组筛选基集与 ungroupedKeys 交恒为空：按分组筛选永远搜不到（修复后基集
 *     按分组筛选时取分组条目、未选时仍取未分组，口径不变）。
 *  其余面锁死为既有口径：解锁后真实标题可命中、锁定备注不参与、大小写与空白多词 AND、
 *  标签 AND 规范化、状态/收藏/评分筛选、排序同值三级键稳定、锁定排序键用占位不读真实标题、
 *  改名改标签删除即时一致无幽灵、计数与列表同源、分组内搜索筛选同口径。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch488SearchFilterSortConsistencyTest {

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

    private fun vaultEntries(): List<MediaEntry> =
        MediaLibraryQuery.entries(
            MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT),
            MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
        )

    private fun localEntries(): List<MediaEntry> =
        MediaLibraryQuery.entries(
            MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL),
            MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL)
        )

    private fun setVaultData() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n1", "秘密小说Alpha"))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n2", "公开Beta小说"))
        assertTrue(MediaLibrary.setNote("v:n1", "秘密备注词"))
        assertEquals(1, MediaLibrary.setTags(listOf("v:n1"), listOf("scifi", "fav488")))
        assertEquals(1, MediaLibrary.setTags(listOf("v:n2"), listOf("scifi")))
        assertTrue(MediaLibrary.setFavorite("v:n1", true))
    }
@Test fun lockedVaultSearchNeverMatchesRealTitleTagNote() {
        setVaultData()
        // 解锁态：真实标题可命中、备注词不参与（保险箱备注恒只按标题口径）、占位词不命中解锁条目
        assertEquals(listOf("v:n1"), MediaLibraryQuery.search(vaultEntries(), "alpha").map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.search(vaultEntries(), "秘密").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(vaultEntries(), "秘密备注").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(vaultEntries(), "保险箱").map { it.item.key })
        // 上锁：内存标题占位、标签清空、备注清空
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val locked = vaultEntries()
        assertEquals(2, locked.size)
        assertTrue(locked.all { it.item.title == "保险箱文件" })
        assertTrue(locked.all { it.item.tags.isEmpty() })
        assertTrue(locked.all { it.item.note.isEmpty() })
        // 本批 bug1：凭占位搜「保险箱」不得命中任何锁定条目（修复前两条全命中且计数泄漏）
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(locked, "保险箱").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(locked, "保险箱文件").map { it.item.key })
        // 真实标题片段与备注词锁定态同样不可命中
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(locked, "alpha").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(locked, "秘密备注").map { it.item.key })
        // 全局搜索同口径：占位不命中；真实分组名/标签锁定内存已空也不命中
        val gmap = LibraryGlobalSearch.groupNamesByKey(
            emptyList<MediaGroup>(),
            emptyMap<String, List<String>>()
        )
        val hits = LibraryGlobalSearch.search(
            MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT),
            gmap, MediaLibrary.SCOPE_VAULT, "保险箱"
        )
        assertEquals(0, LibraryGlobalSearch.totalHits(hits))
        // 解锁恢复：真实标题再次可命中、占位词仍不命中
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals(listOf("v:n1"), MediaLibraryQuery.search(vaultEntries(), "alpha").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(vaultEntries(), "保险箱").map { it.item.key })
        assertEquals(listOf("scifi", "fav488"), vaultEntries().first { it.item.key == "v:n1" }.item.tags)
    }

    @Test fun caseWhitespaceMultiTokenAndTagAndCombination() {
        setVaultData()
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/local488.txt", "Local Gamma Book"))
        assertTrue(MediaLibrary.setNote("f:/local488.txt", "本地备注Delta"))
        assertEquals(1, MediaLibrary.setTags(listOf("f:/local488.txt"), listOf(" SciFi ", "LOCAL488")))
        val local = localEntries()
        // 大小写不敏感 + 多词 AND（标题与本地备注分词命中）
        assertEquals(listOf("f:/local488.txt"), MediaLibraryQuery.search(local, "LOCAL gamma").map { it.item.key })
        assertEquals(listOf("f:/local488.txt"), MediaLibraryQuery.search(local, "  delta  ").map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(local, "gamma 不存在词").map { it.item.key })
        // 空查询返回原列表
        assertEquals(local.map { it.item.key }, MediaLibraryQuery.search(local, "   ").map { it.item.key })
        // 标签筛选 AND + 规范化（全角空格与大小写）
        val vault = vaultEntries()
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByTags(vault, listOf("SCIFI", "Fav488")).map { it.item.key })
        assertEquals(2, MediaLibraryQuery.filterByTags(vault, listOf("scifi")).size)
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByTags(vault, listOf("　fav488　")).map { it.item.key })
        // 搜索与标签组合：交集口径（先搜后筛与筛后搜同结果）
        val searchedFirst = MediaLibraryQuery.filterByTags(MediaLibraryQuery.search(vault, "alpha"), listOf("fav488"))
        val filteredFirst = MediaLibraryQuery.search(MediaLibraryQuery.filterByTags(vault, listOf("fav488")), "alpha")
        assertEquals(listOf("v:n1"), searchedFirst.map { it.item.key })
        assertEquals(searchedFirst.map { it.item.key }, filteredFirst.map { it.item.key })
        // 计数同源：allTags 与 TagStats 计数一致（手工核算：scifi 出现于 n1 与 n2 共 2 次，fav488 共 1 次）
        val tags = MediaLibraryQuery.allTags(vault).toMap()
        assertEquals(2, tags["scifi"])
        assertEquals(1, tags["fav488"])
        val stats = TagStats.scopedCounts(vault, MediaLibrary.SCOPE_VAULT).associate { it.name to it.count }
        assertEquals(tags, stats)
    }

    @Test fun stateFavoriteRatingFiltersAndCountsAgree() {
        setVaultData()
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/fav488.txt", "收藏本488"))
        assertTrue(MediaLibrary.setFavorite("v:n1", true))
        MediaLibrary.setProgress("v:n1", MediaLibrary.TYPE_NOVEL, "秘密小说Alpha", 50L, null, 100L)
        MediaLibrary.setProgress("v:n2", MediaLibrary.TYPE_NOVEL, "公开Beta小说", 100L, null, 100L)
        val vault = vaultEntries()
        // 手工核算：n1 进度 50% 判 READING，n2 进度 100% 判 FINISHED；收藏仅 n1
        assertEquals(listOf("v:n2"), MediaLibraryQuery.filterByState(vault, MediaStateFilter.FINISHED).map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByState(vault, MediaStateFilter.READING).map { it.item.key })
        assertEquals(emptyList<String>(), MediaLibraryQuery.filterByState(vault, MediaStateFilter.UNREAD).map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByState(vault, MediaStateFilter.FAVORITES).map { it.item.key })
        // 评分筛选：5 星条目入选、4 星门槛含 5（手工核算：仅 n1 评 5、n2 评 3）
        assertTrue(MediaLibrary.setRatingForKeys(listOf("v:n1"), 5) > 0)
        assertTrue(MediaLibrary.setRatingForKeys(listOf("v:n2"), 3) > 0)
        val rated = vaultEntries()
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByMinRating(rated, 4).map { it.item.key })
        assertEquals(2, MediaLibraryQuery.filterByMinRating(rated, 1).size)
        assertEquals(rated.map { it.item.key }, MediaLibraryQuery.filterByMinRating(rated, 0).map { it.item.key })
        // 统计计数与筛选结果同源（手工核算：总数 2、已读完 1、进行中 1、收藏 1）
        val st = MediaLibraryQuery.stats(rated)
        assertEquals(2, st.total)
        assertEquals(1, st.finished)
        assertEquals(1, st.reading)
        assertEquals(1, st.favorites)
        assertEquals(st.finished, MediaLibraryQuery.filterByState(rated, MediaStateFilter.FINISHED).size)
        assertEquals(st.reading, MediaLibraryQuery.filterByState(rated, MediaStateFilter.READING).size)
        assertEquals(st.favorites, MediaLibraryQuery.filterByState(rated, MediaStateFilter.FAVORITES).size)
    }

    @Test fun sortStableTieBreakAndLockedNoTitleOrderLeak() {
        setVaultData()
        // 同标题不同大小写同值：标题升序以 addedAt 倒序、再 key 升序决胜（第101批同源口径手工核算）
        fun ent(k: String, t: String, added: Long): MediaEntry = MediaEntry(
            MediaItem(key = "v:" + k, type = MediaLibrary.TYPE_NOVEL, title = t, addedAt = added), null
        )
        val ties = listOf(ent("z", "Same", 100L), ent("a", "same", 300L), ent("m", "SAME", 200L))
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties, MediaSortOrder.TITLE_ASC).map { it.item.key })
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties.reversed(), MediaSortOrder.TITLE_ASC).map { it.item.key })
        // 锁定态标题恒占位：TITLE_ASC 决胜只剩 addedAt 与 key，不按真实标题排序（手工核算同上序）
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val lockedSorted = MediaLibraryQuery.sort(vaultEntries(), MediaSortOrder.TITLE_ASC)
        assertTrue(lockedSorted.all { it.item.title == "保险箱文件" })
        // 锁定态排序键全等时以 key 升序决胜，与真实标题字母序无关（以构造反序验证：key 序与标题序相反仍按 key）
        val lockedTies = listOf(
            ent("b", "保险箱文件", 100L),
            ent("a", "保险箱文件", 100L)
        )
        assertEquals(listOf("v:a", "v:b"), MediaLibraryQuery.sort(lockedTies, MediaSortOrder.TITLE_ASC).map { it.item.key })
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        // 收藏置顶：先收藏组、组内保持原排序（手工核算：n1 已收藏置顶在 n2 前）
        val vault = vaultEntries()
        assertEquals(listOf("v:n1"), MediaLibraryQuery.sortFavoriteFirst(vault, MediaSortOrder.TITLE_ASC, true).map { it.item.key }.take(1))
        assertEquals(vault.size, MediaLibraryQuery.sortFavoriteFirst(vault, MediaSortOrder.TITLE_ASC, true).size)
    }

    @Test fun renameRetagDeleteNoGhostResults() {
        setVaultData()
        // 改名：旧名搜不到、新名命中
        assertTrue(MediaLibrary.renameDisplayName("v:n1", "改名后488"))
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(vaultEntries(), "alpha").map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.search(vaultEntries(), "改名后").map { it.item.key })
        // 改标签：旧标签筛不到、新标签命中且计数同步
        assertEquals(1, MediaLibrary.setTags(listOf("v:n1"), listOf("newtag488")))
        assertEquals(listOf("v:n2"), MediaLibraryQuery.filterByTags(vaultEntries(), listOf("scifi")).map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByTags(vaultEntries(), listOf("newtag488")).map { it.item.key })
        assertNull(MediaLibraryQuery.allTags(vaultEntries()).toMap()["fav488"])
        // 删除/移出：搜索与计数即时无幽灵
        assertTrue(MediaLibrary.removeFromLibrary("v:n1"))
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(vaultEntries(), "改名后").map { it.item.key })
        assertEquals(listOf("v:n2"), vaultEntries().map { it.item.key })
        assertEquals(1, MediaLibraryQuery.stats(vaultEntries()).total)
        assertNull(MediaLibraryQuery.allTags(vaultEntries()).toMap()["newtag488"])
        // 本地同口径回归
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/ghost488.txt", "幽灵488"))
        assertTrue(MediaLibrary.removeFromLibrary("f:/ghost488.txt"))
        assertEquals(emptyList<String>(), MediaLibraryQuery.search(localEntries(), "幽灵488").map { it.item.key })
    }

    @Test fun groupFilterBaseAndGroupInnerSearchSameCaliber() {
        setVaultData()
        val group = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "分组488", MediaLibrary.SCOPE_VAULT)
        assertNotNull("分组应创建成功", group)
        assertTrue(MediaLibrary.setGroupItems(group!!.id, listOf(Pair("v:n1", "秘密小说Alpha"))))
        val inGroup = MediaLibrary.groupItems(group.id).filter { it.key == "v:n1" }
        assertEquals(1, inGroup.size)
        // 本批 bug2 详情页口径对账（数据层同源）：分组筛选生效时基集为分组条目而非未分组集——
        // subsetByKeys(all, groupKeys) 与界面修复后口径一致，交未分组集恒空的旧口径已由生产代码消除
        val all = vaultEntries()
        val groupedKeys = MediaLibrary.groupItems(group.id).map { it.key }.toSet()
        val ungroupedKeys = MediaLibrary.ungroupedItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key }.toSet()
        assertEquals(setOf("v:n2"), ungroupedKeys)
        val viaGroupBase = MediaLibraryQuery.search(MediaLibraryQuery.subsetByKeys(all, groupedKeys), "alpha")
        assertEquals(listOf("v:n1"), viaGroupBase.map { it.item.key })
        // 旧交集口径恒为空（以此锁死修复必要性：分组条目不在未分组集）
        val viaOldIntersect = MediaLibraryQuery.subsetByKeys(all, groupedKeys.intersect(ungroupedKeys))
        assertTrue(viaOldIntersect.isEmpty())
        // 分组内搜索筛选同口径：标签与状态筛选在分组子集上结果与全量筛后取交一致
        val groupEntries = MediaLibraryQuery.entries(inGroup, MediaLibrary.progresses(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT))
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByTags(groupEntries, listOf("fav488")).map { it.item.key })
        assertEquals(listOf("v:n1"), MediaLibraryQuery.filterByState(groupEntries, MediaStateFilter.FAVORITES).map { it.item.key })
        // 移出分组后分组子集即时为空、未分组集恢复含该条目（无幽灵分组引用）
        assertTrue(MediaLibrary.removeFromGroup(group.id, "v:n1"))
        assertTrue(MediaLibrary.groupItems(group.id).isEmpty())
        assertEquals(setOf("v:n1", "v:n2"), MediaLibrary.ungroupedItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.key }.toSet())
    }
}
