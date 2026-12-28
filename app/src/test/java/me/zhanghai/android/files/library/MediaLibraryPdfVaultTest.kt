package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

/** 第136批：保险箱 PDF 书签上锁清空内存、解锁从磁盘恢复（只含页码数字、备注恒空），
 *  锁定态不得经 pdfBookmarksOf 泄露、不得落盘明文备注。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaLibraryPdfVaultTest {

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

    @Test fun pdfBookmarksLockClearsAndUnlockRestores() {
        cipher.unlock()
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_PDF, "v:doc1", "机密文件"))
        assertTrue(MediaLibrary.addPdfBookmark("v:doc1", PdfBookmark(pageIndex = 5, totalPages = 20, createdAt = 100L)))
        assertTrue(MediaLibrary.flush(5000))
        val text = file.readText(Charsets.UTF_8)
        assertTrue(text.contains("\"pdfBookmarks\""))
        assertFalse("保险箱 PDF 标题不得落盘明文", text.contains("机密文件"))

        // 上锁：内存保险箱 PDF 书签清空，锁定态读不到
        cipher.lock()
        VaultMetadataCiphers.notifyLocked()
        assertTrue(MediaLibrary.pdfBookmarksOf("v:doc1").isEmpty())

        // 解锁：从磁盘重解析恢复（仅页码/总页/时间，备注恒空）
        cipher.unlock()
        VaultMetadataCiphers.notifyUnlocked()
        val restored = MediaLibrary.pdfBookmarksOf("v:doc1")
        assertEquals(1, restored.size)
        assertEquals(5, restored[0].pageIndex)
        assertEquals(20, restored[0].totalPages)
        assertEquals(100L, restored[0].createdAt)
        assertEquals("", restored[0].note)
    }
}
