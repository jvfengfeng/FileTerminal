package me.zhanghai.android.files.vault

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.GeneralSecurityException

class VaultCryptoTest {
    private val key = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)

    @Test fun sealOpenRoundTrip() {
        val plain = "hello vault".toByteArray(Charsets.UTF_8)
        val sealed = VaultCrypto.seal(key, plain)
        assertEquals(plain.size + VaultCrypto.NONCE_BYTES + VaultCrypto.TAG_BYTES, sealed.size)
        assertArrayEquals(plain, VaultCrypto.open(key, sealed))
    }

    @Test fun sealOpenWithAadMismatchFails() {
        val sealed = VaultCrypto.seal(key, byteArrayOf(1, 2, 3), "dek:id-1".toByteArray())
        assertThrows(GeneralSecurityException::class.java) {
            VaultCrypto.open(key, sealed, "dek:other".toByteArray())
        }
    }

    @Test fun openTooShortFails() {
        assertThrows(GeneralSecurityException::class.java) {
            VaultCrypto.open(key, ByteArray(VaultCrypto.NONCE_BYTES))
        }
    }

    @Test fun chunkRoundTripAndTamperFails() {
        val data = ByteArray(10000) { (it % 251).toByte() }
        val sealed = VaultCrypto.sealChunk(key, VaultCrypto.chunkNonce(7), data, 0, data.size)
        assertEquals(data.size + VaultCrypto.TAG_BYTES, sealed.size)
        assertArrayEquals(data, VaultCrypto.openChunk(key, VaultCrypto.chunkNonce(7), sealed, 0, sealed.size))
        val tampered = sealed.copyOf().also { it[500] = (it[500].toInt() xor 1).toByte() }
        assertThrows(GeneralSecurityException::class.java) {
            VaultCrypto.openChunk(key, VaultCrypto.chunkNonce(7), tampered, 0, tampered.size)
        }
        // nonce 不同（块序号不同）必须解密失败——防块重排/错位拼接
        assertThrows(GeneralSecurityException::class.java) {
            VaultCrypto.openChunk(key, VaultCrypto.chunkNonce(8), sealed, 0, sealed.size)
        }
    }

    @Test fun deriveKeyRejectsOutOfRangeParams() {
        val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
        assertThrows(IllegalArgumentException::class.java) {
            VaultCrypto.deriveKey("pw", salt, VaultCrypto.MAX_ITERATIONS + 1, 8 * 1024, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            VaultCrypto.deriveKey("pw", salt, 3, VaultCrypto.MIN_MEMORY_KIB - 1, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            VaultCrypto.deriveKey("pw", salt, 3, 8 * 1024, VaultCrypto.MAX_PARALLELISM + 1)
        }
    }

    @Test fun deriveKeyDeterministic() {
        val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
        val a = VaultCrypto.deriveKey("correct horse", salt, 1, VaultCrypto.MIN_MEMORY_KIB, 1)
        val b = VaultCrypto.deriveKey("correct horse", salt, 1, VaultCrypto.MIN_MEMORY_KIB, 1)
        val c = VaultCrypto.deriveKey("wrong horse", salt, 1, VaultCrypto.MIN_MEMORY_KIB, 1)
        assertEquals(VaultCrypto.KEY_BYTES, a.size)
        assertArrayEquals(a, b)
        assertTrue(!a.contentEquals(c))
    }
}
