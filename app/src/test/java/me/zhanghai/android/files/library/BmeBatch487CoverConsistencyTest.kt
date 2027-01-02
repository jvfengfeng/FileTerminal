package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** 第487批：自定义封面与封面缓存联动一致性复查（Robolectric JVM）。
 *  全程生产入口 init/addToLibrary/setCustomCover/customCoverFile/migrateLocalKey/
 *  removeFromLibrary/importBackupData，含真实落盘 library.json 与 library_covers 目录对账。
 *  保险箱密文经 TestCipher 模拟 seal 与 sealChunk 同口径（主密钥不可用不落明文、锁定不解密）。
 *  本批真 bug（以单测锁死）：
 *  1) migrateLocalKey 改名迁移时封面文件已按新键改名、记录却仍留旧文件名，重启后
 *     customCoverFile 恒缺失回退自动封面（显示层不崩但封面永久失效）。
 *  2) 备份导入不核封面文件实存：导入本地条目可携带指向本机不存在文件的记录永久悬空。
 *  3) init 启动清理只删孤儿文件不清悬空记录：文件缺失时指针不清、落盘仍携带。
 *  其余面锁死为既有口径：保险箱加密落盘与锁定恒不可见、换封面删旧文件、
 *  清封面删当前名与记录旧名、删除各路径经 deleteCoverFilesLocked 清文件、
 *  损坏图拒绝落盘、customCoverFile 缺失回 null 走自动封面、移出分组仅删分组引用不删封面。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch487CoverConsistencyTest {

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

    private fun coversDir(): File = File(context.filesDir, "library_covers")

    private fun waitForSave() {
        val deadline = System.currentTimeMillis() + 4000L
        var last = ""
        while (System.currentTimeMillis() < deadline) {
            last = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            if (last.contains("metaVersion")) {
                Thread.sleep(150L)
                val again = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                if (again == last) return
            }
            Thread.sleep(100L)
        }
    }

    private fun pngBytes(): ByteArray {
        val ints = intArrayOf(137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 2, 0, 0, 0, 2, 8, 6, 0, 0, 0, 0, 73, 69, 78, 68, 87, 82, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 82, 96, 52, 238, 135, 12, 217, 11, 0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 13, 65, 65, 65, 65, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 76, 1, 11, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        return ints.map { it.toByte() }.toByteArray()
    }

    private fun itemOf(key: String): MediaItem? {
        val scope = if (key.startsWith("v:")) MediaLibrary.SCOPE_VAULT else MediaLibrary.SCOPE_LOCAL
        val types = listOf(MediaLibrary.TYPE_NOVEL, MediaLibrary.TYPE_MANGA, MediaLibrary.TYPE_VIDEO, MediaLibrary.TYPE_PDF)
        for (t in types) {
            val found = MediaLibrary.libraryItems(t, scope).firstOrNull { it.key == key }
            if (found != null) return found
        }
        return null
    }


    @Test fun replaceClearAndDeleteRecycleCoverFiles() {
        val localKey = "f:/books487a.txt"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, localKey, "books487a.txt"))
        val first = pngBytes()
        val second = pngBytes()
        assertTrue("首图保存应成功", MediaLibrary.setCustomCover(localKey, first))
        val firstFile = MediaLibrary.customCoverFile(localKey)
        assertNotNull("首图文件应存在", firstFile)
        assertArrayEquals("本地封面落盘应为明文原图", first, firstFile!!.readBytes())
        assertEquals("记录名应为键派生名", MediaLibrary.coverFileName(localKey), itemOf(localKey)?.customCover)
        // 目录内应恰一份封面：键派生名文件
        val namesAfterFirst = coversDir().listFiles()?.map { it.name }?.sorted() ?: emptyList<String>()
        assertEquals(listOf(MediaLibrary.coverFileName(localKey)), namesAfterFirst)
        // 换图成功后旧图回收：同名覆盖同内容口径，目录仍恰一份、字节一致
        assertTrue("换图应成功", MediaLibrary.setCustomCover(localKey, second))
        val namesAfterSecond = coversDir().listFiles()?.map { it.name }?.sorted() ?: emptyList<String>()
        assertEquals(namesAfterFirst, namesAfterSecond)
        assertArrayEquals("换图后字节应为新图", second, MediaLibrary.customCoverFile(localKey)!!.readBytes())
        // 损坏图拒绝落盘：记录与文件不变
        assertFalse("损坏图应被拒", MediaLibrary.setCustomCover(localKey, byteArrayOf(1, 2, 3)))
        assertArrayEquals("拒坏图后原图不变", second, MediaLibrary.customCoverFile(localKey)!!.readBytes())
        // 清封面恢复自动：删文件并清记录
        assertTrue("清封面应成功", MediaLibrary.setCustomCover(localKey, null))
        assertNull("清封面后记录应为空", itemOf(localKey)?.customCover)
        assertNull("清封面后文件不应可达", MediaLibrary.customCoverFile(localKey))
        assertEquals("清封面后目录应空", emptyList<String>(), coversDir().listFiles()?.map { it.name } ?: emptyList<String>())
        // 再设图后单条移出媒体库：记录与文件一并清理
        assertTrue(MediaLibrary.setCustomCover(localKey, first))
        assertNotNull(MediaLibrary.customCoverFile(localKey))
        assertTrue("单条移出应成功", MediaLibrary.removeFromLibrary(localKey))
        assertNull("移出后条目不应在", itemOf(localKey))
        assertNull("移出后封面文件不应可达", MediaLibrary.customCoverFile(localKey))
        assertEquals("移出后目录应空", emptyList<String>(), coversDir().listFiles()?.map { it.name } ?: emptyList<String>())
    }

    @Test fun vaultCoverEncryptedLockedInvisibleDeleteCleans() {
        val vaultKey = "v:n1"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, vaultKey, "秘密小说487"))
        val png = pngBytes()
        assertTrue("保险箱封面保存应成功", MediaLibrary.setCustomCover(vaultKey, png))
        val coverFile = MediaLibrary.customCoverFile(vaultKey)
        assertNotNull("保险箱封面文件应存在", coverFile)
        assertFalse("保险箱封面落盘不应是明文 PNG", coverFile!!.readBytes().contentEquals(png))
        assertTrue("保险箱封面名应带 enc 后缀", coverFile.name.endsWith(".enc"))
        // 锁定态：解密桥恒不可用、封面字节恒不回（customCoverFile 只回文件本体指针不可见内容）
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        assertFalse("锁定态保险箱标题不应为真实文件名", MediaLibrary.titleOf(vaultKey) == "秘密小说487")
        assertNotNull("锁定态封面文件本体仍在（仅占位不可见）", MediaLibrary.customCoverFile(vaultKey))
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("解锁后标题应恢复", "秘密小说487", MediaLibrary.titleOf(vaultKey))
        // 彻底删除路径同口径：批量移出删文件与记录
        assertEquals("批量移出应删一条", 1, MediaLibrary.removeFromLibrary(listOf(vaultKey)))
        assertNull("批量移出后条目不应在", itemOf(vaultKey))
        assertNull("批量移出后封面文件不应可达", MediaLibrary.customCoverFile(vaultKey))
        assertFalse("保险箱封面文件应已被删", File(coversDir(), MediaLibrary.coverFileName(vaultKey)).exists())
        // 上锁时设封面应被拒（sealChunk 回 null 不落盘）
        val vaultKey2 = "v:n2"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, vaultKey2, "第二秘密487"))
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        assertFalse("锁定态设保险箱封面应被拒", MediaLibrary.setCustomCover(vaultKey2, png))
        assertNull("锁定态设封面不应产生文件", MediaLibrary.customCoverFile(vaultKey2))
        assertNull("锁定态设封面不应记录", itemOf(vaultKey2)?.customCover)
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
    }

    @Test fun migrateLocalKeyRecordFollowsRenamedFile() {
        val oldPath = "/books487old.txt"
        val newPath = "/books487new.txt"
        val oldKey = "f:$oldPath"
        val newKey = "f:$newPath"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, oldKey, "books487old.txt"))
        val png = pngBytes()
        assertTrue(MediaLibrary.setCustomCover(oldKey, png))
        val oldCoverName = MediaLibrary.coverFileName(oldKey)
        val newCoverName = MediaLibrary.coverFileName(newKey)
        assertFalse("新旧派生名应不同", oldCoverName == newCoverName)
        assertTrue("迁移应成功", MediaLibrary.migrateLocalKey(oldPath, newPath))
        // 本批 bug1：文件已改名，记录必须同步为新派生名（修复前仍为旧名，重启后恒回退自动封面）
        assertEquals("迁移后记录名应为新键派生名", newCoverName, itemOf(newKey)?.customCover)
        assertNotNull("迁移后封面文件应按新键可达", MediaLibrary.customCoverFile(newKey))
        assertArrayEquals("迁移后封面字节应不变", png, MediaLibrary.customCoverFile(newKey)!!.readBytes())
        assertFalse("旧名文件应已被改名走", File(coversDir(), oldCoverName).exists())
        assertNull("旧键条目应不存在", itemOf(oldKey))
        // 落盘重启对账：flush 后 re-init，记录与文件仍可达（修复前重启即自愈清空，封面永久失效）
        MediaLibrary.flush()
        waitForSave()
        MediaLibrary.init(context)
        assertEquals("重启后记录名应仍为新键派生名", newCoverName, itemOf(newKey)?.customCover)
        assertNotNull("重启后封面文件应仍可达", MediaLibrary.customCoverFile(newKey))
    }

    @Test fun importMissingCoverRecordSelfHealsToAuto() {
        // 本机不存在的封面记录经备份导入：导入后即清记录回退自动封面（本批 bug2）
        val danglingKey = "f:/dangling487.txt"
        val danglingCoverName = "cover_dangling487_missing.jpg"
        val inc = LibraryBackupData(
            items = listOf(MediaItem(key = danglingKey, type = MediaLibrary.TYPE_NOVEL, title = "悬空封面487", addedAt = 2L, customCover = danglingCoverName)),
            groups = emptyList<LibraryBackupGroup>(),
            progresses = emptyList<MediaProgress>() 
        )
        MediaLibrary.importBackupData(inc)
        val item = itemOf(danglingKey)
        assertNotNull("导入条目应在", item)
        assertNull("缺失封面记录导入后应自愈为空（回退自动封面）", item?.customCover)
        assertNull("缺失封面不应可达", MediaLibrary.customCoverFile(danglingKey))
        // 有实存文件的导入记录保留原样（自愈不误伤）
        val realKey = "f:/real487.txt"
        val realPng = pngBytes()
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, realKey, "real487.txt"))
        assertTrue(MediaLibrary.setCustomCover(realKey, realPng))
        val realCoverName = MediaLibrary.coverFileName(realKey)
        val incReal = LibraryBackupData(
            items = listOf(MediaItem(key = realKey, type = MediaLibrary.TYPE_NOVEL, title = "real487.txt", addedAt = 3L, customCover = realCoverName)),
            groups = emptyList<LibraryBackupGroup>(),
            progresses = emptyList<MediaProgress>() 
        )
        MediaLibrary.importBackupData(incReal)
        assertEquals("实存封面记录应保留", realCoverName, itemOf(realKey)?.customCover)
        assertNotNull("实存封面应仍可达", MediaLibrary.customCoverFile(realKey))
    }

    @Test fun initStartupHealsMissingCoverRecord() {
        // 记录指向已删文件：进程重启（init）时记录侧自愈清指针（本批 bug3）
        val localKey = "f:/gone487.txt"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, localKey, "gone487.txt"))
        assertTrue(MediaLibrary.setCustomCover(localKey, pngBytes()))
        val coverName = MediaLibrary.coverFileName(localKey)
        assertTrue(File(coversDir(), coverName).isFile)
        // 外部清缓存等路径删图（模拟）：文件缺失、记录悬空
        assertTrue("删图故障注入应成功", File(coversDir(), coverName).delete())
        assertNull("文件缺失时 customCoverFile 恒回 null（回退自动封面不崩）", MediaLibrary.customCoverFile(localKey))
        // 重启 init：记录应被清、落盘不再携带悬空指针
        MediaLibrary.flush()
        waitForSave()
        MediaLibrary.init(context)
        assertNull("重启自愈后记录应为空", itemOf(localKey)?.customCover)
        assertNull("重启后文件仍不应可达", MediaLibrary.customCoverFile(localKey))
        MediaLibrary.flush()
        waitForSave()
        val disk = file.readText(Charsets.UTF_8)
        assertFalse("落盘不应再携带已删封面名", disk.contains(coverName))
        // 完好封面在重启下保留（自愈不误伤）
        val keepKey = "f:/keep487.txt"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, keepKey, "keep487.txt"))
        assertTrue(MediaLibrary.setCustomCover(keepKey, pngBytes()))
        MediaLibrary.flush()
        waitForSave()
        MediaLibrary.init(context)
        assertEquals("完好封面记录重启应保留", MediaLibrary.coverFileName(keepKey), itemOf(keepKey)?.customCover)
        assertNotNull("完好封面文件重启应可达", MediaLibrary.customCoverFile(keepKey))
    }

    @Test fun removeFromGroupKeepsCoverFile() {
        // 移出单个分组仅删分组引用：条目与封面文件保留（与删除条目口径区分）
        val localKey = "f:/group487.txt"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, localKey, "group487.txt"))
        assertTrue(MediaLibrary.setCustomCover(localKey, pngBytes()))
        val group = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "分组487", MediaLibrary.SCOPE_LOCAL)
        assertNotNull("分组应创建成功", group)
        assertTrue(MediaLibrary.setGroupItems(group!!.id, listOf(Pair(localKey, "group487.txt"))))
        assertEquals("分组应含一条", 1, MediaLibrary.groupItems(group.id).size)
        assertTrue("移出分组应成功", MediaLibrary.removeFromGroup(group.id, localKey))
        assertEquals("移出后分组应为空", 0, MediaLibrary.groupItems(group.id).size)
        assertNotNull("移出分组后条目封面应保留", MediaLibrary.customCoverFile(localKey))
        assertEquals("移出分组后记录应保留", MediaLibrary.coverFileName(localKey), itemOf(localKey)?.customCover)
        // 删分组本身同样不删条目封面
        assertTrue(MediaLibrary.deleteGroup(group.id))
        assertNotNull("删分组后封面应保留", MediaLibrary.customCoverFile(localKey))
    }
}
