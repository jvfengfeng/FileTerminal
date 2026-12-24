/*
 * 保险箱文件随机读取器：按块解密，支持任意位置 seek（供预览、导出与后续视频播放器复用）。
 */

package me.zhanghai.android.files.vault

import me.zhanghai.android.files.core.content.ContentReader
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile

class VaultFileReader(
    private val blob: File,
    private val dek: ByteArray,
    override val size: Long,
    private val chunkSize: Int
) : Closeable, ContentReader {
    private val raf = RandomAccessFile(blob, "r")
    private var cachedIndex = -1L
    private var cachedPlain: ByteArray? = null

    @Synchronized
    override fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (position >= size) return -1
        if (length == 0) return 0
        var pos = position
        var out = offset
        var remaining = minOf(length.toLong(), size - pos).toInt()
        val total = remaining
        while (remaining > 0) {
            val chunkIndex = pos / chunkSize
            val inChunk = (pos % chunkSize).toInt()
            val plain = loadChunk(chunkIndex)
            val available = minOf(remaining, plain.size - inChunk)
            System.arraycopy(plain, inChunk, buffer, out, available)
            pos += available
            out += available
            remaining -= available
        }
        return total
    }

    private fun loadChunk(index: Long): ByteArray {
        if (index == cachedIndex) return cachedPlain!!
        val start = index * chunkSize
        val plainLength = minOf(chunkSize.toLong(), size - start).toInt()
        val cipherLength = plainLength + VaultCrypto.TAG_BYTES
        val ciphertext = ByteArray(cipherLength)
        raf.seek(index * (chunkSize + VaultCrypto.TAG_BYTES))
        raf.readFully(ciphertext)
        val plain = try {
            VaultCrypto.openChunk(
                dek, VaultCrypto.chunkNonce(index), ciphertext, 0, cipherLength
            )
        } catch (t: Throwable) {
            // 解密失败（数据损坏/认证失败/内存不足）：立即清零旧缓存块，不保留明文
            runCatching { cachedPlain?.fill(0) }
            cachedPlain = null
            cachedIndex = -1
            throw t
        }
        // 切换缓存块前先清零旧块的明文，减少敏感内容在堆中的停留时间
        cachedPlain?.fill(0)
        cachedIndex = index
        cachedPlain = plain
        return plain
    }

    override fun inputStream(): InputStream = object : InputStream() {
        private var position = 0L

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n <= 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray): Int = read(b, 0, b.size)

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = this@VaultFileReader.read(position, b, off, len)
            if (n > 0) position += n
            return n
        }
    }

    override fun close() {
        runCatching { raf.close() }
        dek.fill(0)
        // 关闭前主动清零当前缓存的明文块
        cachedPlain?.fill(0)
        cachedPlain = null
        cachedIndex = -1
    }
}
