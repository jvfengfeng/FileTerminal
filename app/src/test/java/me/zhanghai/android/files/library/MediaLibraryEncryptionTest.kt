package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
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

/**
 * library.json v2 加密：保险箱条目标题只写密文，主密钥不可用时不写明文；
 * 上锁清内存明文保留密文；解锁后恢复。用独立测试密钥模拟 VaultManager 的 seal/open。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaLibraryEncryptionTest {

    private val testKey = ByteArray(32) { (it * 7 + 3).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 1).toByte() }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(aad)
            return Base64.getEncoder().encodeToString(nonce + cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)))
        }
        override fun open(encoded: String): String? {
            if (!unlocked.value) return null
            return try {
                val bytes = Base64.getDecoder().decode(encoded)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, 0, 12))
                cipher.updateAAD(aad)
                String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            } catch (e: Exception) { null }
        }
        override fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long { val b=input.readBytes(); val s=seal(String(b, Charsets.UTF_8)) ?: return -1L; val raw=java.util.Base64.getDecoder().decode(s); write(raw,0,raw.size); return b.size.toLong() }
        override fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit) { val raw=input.readBytes(); val plain=open(java.util.Base64.getEncoder().encodeToString(raw)) ?: throw java.io.IOException("locked"); val b=plain.toByteArray(Charsets.UTF_8); write(b,0,b.size) }
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce=ByteArray(12){(it+1).toByte()}; val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key,"AES"), GCMParameterSpec(128,nonce)); c.updateAAD(aad); return nonce + c.doFinal(data,offset,length) }
        override fun openChunk(sealed: ByteArray): ByteArray { if (!unlocked.value) throw java.io.IOException("locked"); val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key,"AES"), GCMParameterSpec(128,sealed,0,12)); c.updateAAD(aad); return c.doFinal(sealed,12,sealed.size-12) }
        fun lock() { unlocked.value = false }
        fun unlock() { unlocked.value = true }
    }

    @After fun tearDown() { VaultMetadataCiphers.cipher = null; VaultMetadataCiphers.onUnlocked = null; VaultMetadataCiphers.onLocked = null }

    private lateinit var context: Context
    private lateinit var file: File
    private lateinit var cipher: TestCipher

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.let { it.deleteRecursively() }
        file = File(context.filesDir, "library.json")
        file.parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
    }

    private fun writeV1() {
        file.writeText(
            "{\"groups\":[{\"id\":\"g1\",\"type\":\"novel\",\"name\":\"组\",\"createdAt\":1,\"scope\":\"vault\",\"items\":[{\"key\":\"v:n1\",\"addedAt\":10}]}]," +
            "\"items\":[{\"key\":\"v:n1\",\"type\":\"novel\",\"title\":\"秘密小说\",\"addedAt\":10},{\"key\":\"f:/a.txt\",\"type\":\"novel\",\"title\":\"本地小说\",\"addedAt\":11}]," +
            "\"titles\":{\"v:n1\":\"秘密小说\",\"f:/a.txt\":\"本地小说\"}," +
            "\"progress\":{\"v:n1\":{\"type\":\"novel\",\"title\":\"秘密小说\",\"value\":5,\"extra\":null,\"updatedAt\":100,\"total\":10}}}"
        )
    }

    private fun waitForSave(maxMs: Long = 3000) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < maxMs) {
            if (file.exists() && file.readText(Charsets.UTF_8).contains("metaVersion")) return
            Thread.sleep(100)
        }
    }

    @Test fun v1PlaintextMigratesToEncryptedV2OnUnlock() {
        writeV1()
        MediaLibrary.init(context) // 此时上锁：保险箱标题应以密文/占位处理，不应把明文当普通标题缓存
        cipher.unlock()
        VaultMetadataCiphers.notifyUnlocked()
        waitForSave()
        val text = file.readText(Charsets.UTF_8)
        assertTrue(text.contains("\"metaVersion\":2"))
        assertFalse("不应落盘保险箱明文标题", text.contains("秘密小说"))
        assertTrue("本地小说应保留明文", text.contains("本地小说"))
        assertTrue(text.contains("titleEnc"))
        // 内存恢复明文供显示
        val titles = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).map { it.title }
        assertTrue(titles.contains("秘密小说"))
    }

    @Test fun lockedSaveNeverWritesVaultPlaintext() {
        cipher.unlock()
        MediaLibrary.init(context)
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n2", "另一个秘密")
        waitForSave()
        assertFalse(file.readText(Charsets.UTF_8).contains("另一个秘密"))
        // 上锁后清内存、再触发保存，仍不应出现明文
        cipher.lock()
        VaultMetadataCiphers.notifyLocked()
        MediaLibrary.setFavorite("v:n2", true)
        // 等上锁后的那次落盘真正完成（文件出现 favorite 字段）再断言，避免读到上锁前的旧文件
        run {
            val deadline = System.currentTimeMillis() + 5000
            while (System.currentTimeMillis() < deadline) {
                val txt = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                if (txt.contains("\"favorite\"")) break
                Thread.sleep(100)
            }
        }
        waitForSave()
        val text = file.readText(Charsets.UTF_8)
        assertFalse(text.contains("另一个秘密"))
        assertTrue(text.contains("titleEnc"))
        // 上锁内存标题为占位
        val item = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n2" }
        assertEquals("保险箱文件", item.title)
        // 解锁后恢复
        cipher.unlock()
        VaultMetadataCiphers.notifyUnlocked()
        val restored = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n2" }
        assertEquals("另一个秘密", restored.title)
    }

    @Test fun wrongKeyCannotDecrypt() {
        // 用测试密钥加密的密文，换一把密钥应解密失败返回 null（VaultCrypto.open 抛错被桥吞掉）
        val other = ByteArray(32) { 9 }
        val enc = cipher.apply { unlock() }.seal("秘密")
        assertTrue(enc != null)
        val bad = TestCipher(other, metaAad).apply { unlock() }
        assertEquals(null, bad.open(enc!!))
    }

    @Test fun batchOperations() {
        MediaLibrary.init(context)
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/1.txt", "一")
        MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/2.txt", "二")
        assertEquals(2, MediaLibrary.setFavorite(listOf("f:/1.txt", "f:/2.txt"), true))
        assertEquals(2, MediaLibrary.setReadOverride(listOf("f:/1.txt", "f:/2.txt"), true))
        assertEquals(1, MediaLibrary.setTags(listOf("f:/1.txt"), listOf("SciFi", " scifi ")))
        val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL)
        assertTrue(items.all { it.favorite })
        val g = MediaLibrary.createGroup(MediaLibrary.TYPE_NOVEL, "G", MediaLibrary.SCOPE_LOCAL)!!
        assertEquals(2, MediaLibrary.addToGroup(g.id, listOf("f:/1.txt", "f:/2.txt")))
        assertEquals(0, MediaLibrary.addToGroup(g.id, listOf("f:/1.txt"))) // 幂等
        assertEquals(1, MediaLibrary.removeFromGroup(g.id, listOf("f:/1.txt")))
        assertEquals(2, MediaLibrary.removeFromLibrary(listOf("f:/1.txt", "f:/2.txt")))
    }
}
