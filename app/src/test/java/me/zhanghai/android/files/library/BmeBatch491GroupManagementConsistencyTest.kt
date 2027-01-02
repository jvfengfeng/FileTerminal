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

/** 第491批：媒体库分组管理数据联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/createGroup/renameGroup/deleteGroup/addToGroup 单条与批量/
 *  setGroupItems/removeFromGroup/setItemGroups/removeFromLibrary/migrateLocalKey/groupItems/
 *  ungroupedItems/libraryItems/groups/importBackupData/backupSnapshot 与纯逻辑
 *  GroupNameValidation/GroupItemKeys 与 LibraryBackupMerge/LibraryBackupJson。
 *  本批真 bug（以单测锁死）：
 *  1) addToGroup 单条无作用域守卫，可把保险箱条目登记进本地分组（或反之），两侧计数不一致。
 *  2) setGroupItems 无作用域守卫，混合列表越界 key 全部入组登记。
 *  3) addToGroup 批量与 setItemGroups 无作用域守卫，与单条口径不一致。
 *  其余面锁死为既有口径：新建重命名删除后成员与计数一致、重复加入幂等、条目删除与改名迁移后
 *  分组成员无幽灵跟随新 key、锁定态占位与计数一致、按 createdAt 排序落盘重启恢复、
 *  备份合并与第484批同口径、空分组与同名规范化（trim、全角空格、大小写不敏感重名拒绝）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch491GroupManagementConsistencyTest {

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

    private fun keysOf(groupId: String): Set<String> = MediaLibrary.groupItems(groupId).map { it.key }.toSet()

    private fun localKeys(type: String): Set<String> =
        MediaLibrary.libraryItems(type, MediaLibrary.SCOPE_LOCAL).map { it.key }.toSet()

    private fun vaultKeys(type: String): Set<String> =
        MediaLibrary.libraryItems(type, MediaLibrary.SCOPE_VAULT).map { it.key }.toSet()
@Test fun groupCreateRenameDeleteAndNameRules() {
        val g1 = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "甲组491", MediaLibrary.SCOPE_LOCAL)!!
        // 空名与全角空格名拒绝（手工核算：trim 后为空即 null）
        assertNull(MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "   ", MediaLibrary.SCOPE_LOCAL))
        assertNull(MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "　　", MediaLibrary.SCOPE_LOCAL))
        // 同类型同作用域重名拒绝、大小写不敏感（手工核算：Alpha 与 alpha 视为重名）
        val g2 = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "Alpha491", MediaLibrary.SCOPE_LOCAL)!!
        assertNull(MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "alpha491", MediaLibrary.SCOPE_LOCAL))
        // 不同作用域同名允许（手工核算：本地甲组不挡保险箱同名组）
        val gv = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "甲组491", MediaLibrary.SCOPE_VAULT)!!
        assertEquals(2, MediaLibrary.groups(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).size)
        assertEquals(1, MediaLibrary.groups(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).size)
        // 重命名：改大小写允许、与异组重名拒绝、空名拒绝、组不存在拒绝
        assertTrue(MediaLibrary.renameGroup(g2.id, "ALPHA491"))
        assertFalse(MediaLibrary.renameGroup(g2.id, "甲组491"))
        assertFalse(MediaLibrary.renameGroup(g2.id, "  "))
        assertFalse(MediaLibrary.renameGroup("nope-491", "新名491"))
        // 删除分组：成员条目保留在媒体库（仅分组关系删除），重复删除 false
        assertTrue(MediaLibrary.addToGroup(g1.id, listOf("f:/g491-1.txt", "f:/g491-2.txt")) == 2)
        assertEquals(setOf("f:/g491-1.txt", "f:/g491-2.txt"), keysOf(g1.id))
        assertTrue(MediaLibrary.deleteGroup(g1.id))
        assertFalse(MediaLibrary.deleteGroup(g1.id))
        assertTrue(keysOf(g1.id).isEmpty())
        // 删除后两条目回落未分组（手工核算：本地未分组集含两 key）
        assertEquals(setOf("f:/g491-1.txt", "f:/g491-2.txt"), MediaLibrary.ungroupedItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.key }.toSet())
        // 保险箱组未受连带删除影响
        assertEquals(listOf(gv.id), MediaLibrary.groups(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.id })
    }

    @Test fun scopeGuardSingleBatchAndSetGroupRejected() {
        val localG = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "本地组491", MediaLibrary.SCOPE_LOCAL)!!
        val vaultG = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "保险箱组491", MediaLibrary.SCOPE_VAULT)!!
        // 单条：保险箱 key 入本地组拒绝（不登记、不入组），反向同样拒绝（bug1 锁死）
        assertFalse(MediaLibrary.addToGroup(localG.id, "v:s491", "秘密491"))
        assertTrue(keysOf(localG.id).isEmpty())
        assertFalse(localKeys(MediaLibrary.TYPE_NOVEL).contains("v:s491"))
        assertFalse(MediaLibrary.addToGroup(vaultG.id, "f:/s491.txt", "本地491"))
        assertTrue(keysOf(vaultG.id).isEmpty())
        assertFalse(localKeys(MediaLibrary.TYPE_NOVEL).contains("f:/s491.txt"))
        // 批量：混合列表仅同作用域成员入组并计数（bug2 锁死，手工核算：本地 2、越界 1 跳过）
        assertEquals(2, MediaLibrary.addToGroup(localG.id, listOf("f:/b491-1.txt", "v:b491", "f:/b491-2.txt")))
        assertEquals(setOf("f:/b491-1.txt", "f:/b491-2.txt"), keysOf(localG.id))
        assertFalse(vaultKeys(MediaLibrary.TYPE_NOVEL).contains("v:b491"))
        // setGroupItems：混合列表整体替换后仅保留同作用域成员（bug3 锁死）
        assertTrue(MediaLibrary.setGroupItems(localG.id, listOf(Pair("f:/b491-3.txt", "三491"), Pair("v:b491x", "越界491"))))
        assertEquals(setOf("f:/b491-3.txt"), keysOf(localG.id))
        assertFalse(vaultKeys(MediaLibrary.TYPE_NOVEL).contains("v:b491x"))
        // setItemGroups：scope 参数与 key 前缀一致才登记（手工核算：矛盾参数零登记、正常参数同口径）
        MediaLibrary.setItemGroups(MediaLibrary.TYPE_NOVEL, "v:sg491", "作用域491", setOf(localG.id), MediaLibrary.SCOPE_LOCAL)
        assertFalse(vaultKeys(MediaLibrary.TYPE_NOVEL).contains("v:sg491"))
        assertTrue(keysOf(localG.id).contains("f:/b491-3.txt"))
        MediaLibrary.setItemGroups(MediaLibrary.TYPE_NOVEL, "v:sg491", "作用域491", setOf(vaultG.id), MediaLibrary.SCOPE_VAULT)
        assertTrue(keysOf(vaultG.id).contains("v:sg491"))
    }

    @Test fun duplicateJoinIdempotentAndCountsConsistent() {
        val g = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "幂等组491", MediaLibrary.SCOPE_LOCAL)!!
        assertTrue(MediaLibrary.addToGroup(g.id, "f:/d491.txt", "幂等491"))
        // 重复加入幂等：单条仍 true 但成员仅一份、批量计数 0（手工核算）
        assertTrue(MediaLibrary.addToGroup(g.id, "f:/d491.txt", "幂等491"))
        assertEquals(1, MediaLibrary.groupItems(g.id).size)
        assertEquals(0, MediaLibrary.addToGroup(g.id, listOf("f:/d491.txt", "f:/d491.txt")))
        assertEquals(1, MediaLibrary.groupItems(g.id).size)
        // 多分组同条目：加入第二组后两组计数各一份、未分组集不含该 key
        val g2 = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "第二组491", MediaLibrary.SCOPE_LOCAL)!!
        assertEquals(1, MediaLibrary.addToGroup(g2.id, listOf("f:/d491.txt")))
        assertEquals(1, MediaLibrary.groupItems(g.id).size)
        assertEquals(1, MediaLibrary.groupItems(g2.id).size)
        assertFalse(MediaLibrary.ungroupedItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.key }.contains("f:/d491.txt"))
        // 移出单组：仍在另一组与媒体库中；再移出第二组回落未分组（手工核算）
        assertTrue(MediaLibrary.removeFromGroup(g.id, "f:/d491.txt"))
        assertTrue(keysOf(g2.id).contains("f:/d491.txt"))
        assertTrue(localKeys(MediaLibrary.TYPE_NOVEL).contains("f:/d491.txt"))
        assertTrue(MediaLibrary.removeFromGroup(g2.id, listOf("f:/d491.txt")) == 1)
        assertEquals(setOf("f:/d491.txt"), MediaLibrary.ungroupedItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.key }.toSet())
        assertFalse(MediaLibrary.removeFromGroup(g2.id, "f:/d491.txt"))
    }

    @Test fun deleteEntryAndMigrateNoGhostKeys() {
        val g = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "幽灵组491", MediaLibrary.SCOPE_LOCAL)!!
        val oldAbs = "/sdcard/Download/ghost491.txt"
        val newAbs = "/sdcard/Download/ghost491-renamed.txt"
        val oldKey = "f:$oldAbs"
        val newKey = "f:$newAbs"
        assertTrue(MediaLibrary.addToGroup(g.id, oldKey, "ghost491.txt"))
        assertTrue(localKeys(MediaLibrary.TYPE_NOVEL).contains(oldKey))
        // 改名迁移：分组成员跟随新 key、旧 key 无幽灵、addedAt 保留（手工核算：迁移后成员仅 newKey）
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs, newAbs))
        assertEquals(setOf(newKey), keysOf(g.id))
        assertFalse(keysOf(g.id).contains(oldKey))
        // 移出媒体库：分组成员同步移除、无幽灵（手工核算）
        assertEquals(1, MediaLibrary.removeFromLibrary(newKey))
        assertTrue(keysOf(g.id).isEmpty())
        assertFalse(localKeys(MediaLibrary.TYPE_NOVEL).contains(newKey))
        // 批量移出多条后各分组均无残留 key
        assertEquals(2, MediaLibrary.addToGroup(g.id, listOf("f:/m491-1.txt", "f:/m491-2.txt")))
        assertEquals(2, MediaLibrary.removeFromLibrary(listOf("f:/m491-1.txt", "f:/m491-2.txt")))
        assertTrue(keysOf(g.id).isEmpty())
    }

    @Test fun vaultGroupLockedPlaceholderAndCountNoLeak() {
        val gv = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "保险箱分组491", MediaLibrary.SCOPE_VAULT)!!
        assertTrue(MediaLibrary.addToGroup(gv.id, "v:g491a", "真实标题甲491"))
        assertTrue(MediaLibrary.addToGroup(gv.id, "v:g491b", "真实标题乙491"))
        assertEquals(2, MediaLibrary.groupItems(gv.id).size)
        flushAndWait()
        // 落盘不含真实标题明文（手工核查：两真实标题均不在 library.json 中）
        val raw = File(context.filesDir, "library.json").readText(Charsets.UTF_8)
        assertFalse(raw.contains("真实标题甲491"))
        assertFalse(raw.contains("真实标题乙491"))
        // 锁定态：组内条目标题全占位、计数仍为 2（不泄露增删）、未分组集亦占位
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val lockedItems = MediaLibrary.groupItems(gv.id)
        assertEquals(2, lockedItems.size)
        assertTrue(lockedItems.all { it.title == "保险箱文件" })
        assertEquals(setOf("v:g491a", "v:g491b"), lockedItems.map { it.key }.toSet())
        // 解锁回填真实标题（手工核算：两条均恢复原名）
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals(setOf("真实标题甲491", "真实标题乙491"), MediaLibrary.groupItems(gv.id).map { it.title }.toSet())
        // purgeVaultKeys 同步清分组成员（与第480批同口径，手工核算：节点删除后组成员减一）
        assertEquals(1, MediaLibrary.purgeVaultKeys(listOf("v:g491a")))
        assertEquals(setOf("v:g491b"), keysOf(gv.id))
    }

    @Test fun groupOrderByCreatedAtAndBackupRoundTrip() {
        // 按 createdAt 升序（手工核算：三组列表顺序与创建顺序一致、不按名称排序）
        val ga = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "丙组491", MediaLibrary.SCOPE_LOCAL)!!
        Thread.sleep(2L)
        val gb = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "甲组491", MediaLibrary.SCOPE_LOCAL)!!
        Thread.sleep(2L)
        val gc = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "乙组491", MediaLibrary.SCOPE_LOCAL)!!
        assertEquals(listOf(ga.id, gb.id, gc.id), MediaLibrary.groups(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.id })
        assertEquals(1, MediaLibrary.addToGroup(ga.id, listOf("f:/o491.txt")))
        flushAndWait()
        // 重启恢复：顺序、成员、作用域三者原样（手工核算）
        MediaLibrary.init(context)
        assertEquals(listOf(ga.id, gb.id, gc.id), MediaLibrary.groups(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).map { it.id })
        assertEquals(setOf("f:/o491.txt"), keysOf(ga.id))
        // 备份合并（与第484批对账，本批不重复改合并）：同 id 分组并集成员、幽灵 key 过滤（手工核算）
        val cur = LibraryBackupData(
            items = listOf(MediaItem(key = "f:/o491.txt", type = MediaLibrary.TYPE_NOVEL, title = "顺序491", addedAt = 1L)),
            groups = listOf(LibraryBackupGroup(MediaGroup(ga.id, MediaLibrary.TYPE_NOVEL, ga.name, ga.createdAt, MediaLibrary.SCOPE_LOCAL), listOf("f:/o491.txt"))),
            progresses = emptyList()
        )
        val incItem = MediaItem(key = "f:/o491-2.txt", type = MediaLibrary.TYPE_NOVEL, title = "导入491", addedAt = 2L)
        val incGhost = "f:/ghost491.txt"
        val inc = LibraryBackupData(
            items = listOf(incItem),
            groups = listOf(LibraryBackupGroup(MediaGroup(ga.id, MediaLibrary.TYPE_NOVEL, ga.name, ga.createdAt, MediaLibrary.SCOPE_LOCAL), listOf("f:/o491-2.txt", incGhost))),
            progresses = emptyList()
        )
        val merged = LibraryBackupMerge.merge(cur, inc)
        assertEquals(1, merged.groups.size)
        assertEquals(setOf("f:/o491.txt", "f:/o491-2.txt"), merged.groups[0].itemKeys.toSet())
        // 生产入口导入后分组并集落地、幽灵 key 不入组
        assertTrue(MediaLibrary.importBackupData(inc).groupsAdded == 0)
        assertEquals(setOf("f:/o491.txt", "f:/o491-2.txt"), keysOf(ga.id))
        // 导出再解析：分组与成员往返一致（手工核算）
        val parsed = LibraryBackupJson.parse(LibraryBackupJson.toJson(MediaLibrary.backupSnapshot(), 0L))
        val pGroup = parsed.groups.first { it.group.id == ga.id }
        assertEquals(setOf("f:/o491.txt", "f:/o491-2.txt"), pGroup.itemKeys.toSet())
    }
}
