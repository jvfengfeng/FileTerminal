/*
 * 保险箱加密原语：Argon2id 密钥派生 + AES-256-GCM 认证加密（分块）。
 */

package me.zhanghai.android.files.vault

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object VaultCrypto {
    const val KEY_BYTES = 32
    const val NONCE_BYTES = 12
    const val TAG_BYTES = 16
    const val SALT_BYTES = 16
    const val DEFAULT_ITERATIONS = 3
    const val DEFAULT_MEMORY_KIB = 64 * 1024
    const val DEFAULT_PARALLELISM = 1
    const val DEFAULT_CHUNK_SIZE = 1 shl 20

    // Argon2 参数上限：防止被篡改/异常的头部诱导超大内存分配（OOM 或长时间卡死）
    const val MAX_ITERATIONS = 10
    const val MIN_MEMORY_KIB = 8 * 1024
    const val MAX_MEMORY_KIB = 256 * 1024
    const val MAX_PARALLELISM = 4

    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    /** 当前 Java 堆余量是否足以容纳 Argon2 的内存块（含少量对象开销）。 */
    fun hasEnoughHeapForArgon2(memoryKiB: Int): Boolean {
        val runtime = Runtime.getRuntime()
        val used = runtime.totalMemory() - runtime.freeMemory()
        val headroom = runtime.maxMemory() - used
        val required = memoryKiB.toLong() * 1024L + 8L * 1024 * 1024
        return required <= headroom
    }

    fun deriveKey(
        passcode: String,
        salt: ByteArray,
        iterations: Int,
        memoryKiB: Int,
        parallelism: Int
    ): ByteArray {
        require(iterations in 1..MAX_ITERATIONS) { "Unsupported iterations: $iterations" }
        require(memoryKiB in MIN_MEMORY_KIB..MAX_MEMORY_KIB) { "Unsupported memoryKiB: $memoryKiB" }
        require(parallelism in 1..MAX_PARALLELISM) { "Unsupported parallelism: $parallelism" }
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(iterations)
            .withMemoryAsKB(memoryKiB)
            .withParallelism(parallelism)
            .withSalt(salt)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val key = ByteArray(KEY_BYTES)
        generator.generateBytes(passcode.toByteArray(Charsets.UTF_8), key, 0, KEY_BYTES)
        return key
    }

    /** 返回 nonce(12) + ciphertext(+tag)。 */
    fun seal(key: ByteArray, plaintext: ByteArray, aad: ByteArray? = null): ByteArray {
        val nonce = randomBytes(NONCE_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_BYTES * 8, nonce)
        )
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return nonce + ciphertext
    }

    fun open(key: ByteArray, sealed: ByteArray, aad: ByteArray? = null): ByteArray {
        if (sealed.size < NONCE_BYTES + TAG_BYTES) {
            throw GeneralSecurityException("Sealed data too short")
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_BYTES * 8, sealed, 0, NONCE_BYTES)
        )
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
    }

    /** 分块 nonce：8 字节大端块序号 + 4 字节零。 */
    fun chunkNonce(index: Long): ByteArray {
        val nonce = ByteArray(NONCE_BYTES)
        for (i in 0 until 8) {
            nonce[i] = (index ushr (56 - 8 * i)).toByte()
        }
        return nonce
    }

    fun sealChunk(
        key: ByteArray,
        nonce: ByteArray,
        data: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_BYTES * 8, nonce)
        )
        return cipher.doFinal(data, offset, length)
    }

    fun openChunk(
        key: ByteArray,
        nonce: ByteArray,
        data: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_BYTES * 8, nonce)
        )
        return cipher.doFinal(data, offset, length)
    }
}
