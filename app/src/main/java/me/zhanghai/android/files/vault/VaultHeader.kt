/*
 * 保险箱头部：KDF 参数 + 被暗码派生的密钥包裹的主密钥。
 */

package me.zhanghai.android.files.vault

import android.util.Base64
import org.json.JSONObject

/** 头部版本或 KDF 参数超出支持范围（或设备内存不足以完成派生）。 */
class VaultUnsupportedException(message: String) : Exception(message)

internal data class VaultHeader(
    val version: Int,
    val salt: ByteArray,
    val iterations: Int,
    val memoryKiB: Int,
    val parallelism: Int,
    val wrappedMasterKey: ByteArray,
    val chunkSize: Int
) {
    fun toJson(): String = JSONObject().apply {
        put("version", version)
        put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
        put("iterations", iterations)
        put("memoryKiB", memoryKiB)
        put("parallelism", parallelism)
        put("wrappedMasterKey", Base64.encodeToString(wrappedMasterKey, Base64.NO_WRAP))
        put("chunkSize", chunkSize)
    }.toString()

    companion object {
        const val CURRENT_VERSION = 1
        private val WRAP_AAD = "vault-master-key".toByteArray()

        /** 生成新头部与主密钥；堆内存不足以完成 Argon2 时抛 [VaultUnsupportedException]。 */
        fun create(passcode: String): Pair<VaultHeader, ByteArray> {
            if (!VaultCrypto.hasEnoughHeapForArgon2(VaultCrypto.DEFAULT_MEMORY_KIB)) {
                throw VaultUnsupportedException("Not enough heap for Argon2")
            }
            val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
            val masterKey = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
            val kek = try {
                VaultCrypto.deriveKey(
                    passcode, salt, VaultCrypto.DEFAULT_ITERATIONS,
                    VaultCrypto.DEFAULT_MEMORY_KIB, VaultCrypto.DEFAULT_PARALLELISM
                )
            } catch (e: OutOfMemoryError) {
                masterKey.fill(0)
                throw VaultUnsupportedException("Out of memory while deriving key")
            }
            val wrapped = try {
                VaultCrypto.seal(kek, masterKey, WRAP_AAD)
            } finally {
                kek.fill(0)
            }
            val header = VaultHeader(
                CURRENT_VERSION, salt, VaultCrypto.DEFAULT_ITERATIONS,
                VaultCrypto.DEFAULT_MEMORY_KIB, VaultCrypto.DEFAULT_PARALLELISM,
                wrapped, VaultCrypto.DEFAULT_CHUNK_SIZE
            )
            return header to masterKey
        }

        /** 用新暗码重新包裹同一把主密钥：新随机 salt，Argon2 参数沿用现有头部参数。
         *  主密钥本身不变；新 KEK 用后清零副本。参数可传低成本档供单测（生产传现有头部参数）。 */
        fun rewrapMasterKey(
            header: VaultHeader,
            masterKey: ByteArray,
            newPasscode: String,
            iterations: Int = header.iterations,
            memoryKiB: Int = header.memoryKiB,
            parallelism: Int = header.parallelism
        ): VaultHeader {
            if (!VaultCrypto.hasEnoughHeapForArgon2(memoryKiB)) {
                throw VaultUnsupportedException("Not enough heap for Argon2")
            }
            val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
            val kek = try {
                VaultCrypto.deriveKey(newPasscode, salt, iterations, memoryKiB, parallelism)
            } catch (e: OutOfMemoryError) {
                throw VaultUnsupportedException("Out of memory while deriving key")
            }
            val wrapped = try {
                VaultCrypto.seal(kek, masterKey, WRAP_AAD)
            } finally {
                kek.fill(0)
            }
            return VaultHeader(
                CURRENT_VERSION, salt, iterations, memoryKiB, parallelism,
                wrapped, header.chunkSize
            )
        }

        /** 解析并严格校验头部字段边界，损坏/不支持的头部抛出异常。 */
        fun fromJson(json: String): VaultHeader {
            val obj = JSONObject(json)
            val version = obj.getInt("version")
            if (version != CURRENT_VERSION) {
                throw VaultUnsupportedException("Unsupported vault version: $version")
            }
            val salt = Base64.decode(obj.getString("salt"), Base64.NO_WRAP)
            val iterations = obj.getInt("iterations")
            val memoryKiB = obj.getInt("memoryKiB")
            val parallelism = obj.getInt("parallelism")
            val wrappedMasterKey = Base64.decode(obj.getString("wrappedMasterKey"), Base64.NO_WRAP)
            val chunkSize = obj.getInt("chunkSize")
            require(salt.size == VaultCrypto.SALT_BYTES) { "Invalid salt length" }
            if (iterations !in 1..VaultCrypto.MAX_ITERATIONS) {
                throw VaultUnsupportedException("Unsupported iterations: $iterations")
            }
            if (memoryKiB !in VaultCrypto.MIN_MEMORY_KIB..VaultCrypto.MAX_MEMORY_KIB) {
                throw VaultUnsupportedException("Unsupported memoryKiB: $memoryKiB")
            }
            if (parallelism !in 1..VaultCrypto.MAX_PARALLELISM) {
                throw VaultUnsupportedException("Unsupported parallelism: $parallelism")
            }
            require(chunkSize in 64 * 1024..16 * 1024 * 1024) { "Invalid chunkSize" }
            require(wrappedMasterKey.size in (VaultCrypto.KEY_BYTES + VaultCrypto.TAG_BYTES)..4096) {
                "Invalid wrapped master key length"
            }
            return VaultHeader(
                version = version,
                salt = salt,
                iterations = iterations,
                memoryKiB = memoryKiB,
                parallelism = parallelism,
                wrappedMasterKey = wrappedMasterKey,
                chunkSize = chunkSize
            )
        }

        /**
         * 暗码错误或头部损坏时返回 null。
         * 派生参数超出范围或设备可用堆内存不足时抛出 [VaultUnsupportedException]，
         * 不会在参数不受支持的情况下直接尝试分配。
         */
        fun unwrapMasterKey(header: VaultHeader, passcode: String): ByteArray? {
            if (!VaultCrypto.hasEnoughHeapForArgon2(header.memoryKiB)) {
                throw VaultUnsupportedException("Not enough heap for Argon2")
            }
            val kek = try {
                VaultCrypto.deriveKey(
                    passcode, header.salt, header.iterations, header.memoryKiB, header.parallelism
                )
            } catch (e: OutOfMemoryError) {
                throw VaultUnsupportedException("Out of memory while deriving key")
            }
            return try {
                VaultCrypto.open(kek, header.wrappedMasterKey, WRAP_AAD)
            } catch (e: Exception) {
                null
            } finally {
                kek.fill(0)
            }
        }
    }
}
