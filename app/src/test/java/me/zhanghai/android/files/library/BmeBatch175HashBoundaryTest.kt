package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** 第175批：哈希流式读取零字节读与重复全哈希一致性判定纯逻辑单测（断言手工复算）。ZeroReadStream 模拟个别流一次 read 返回 0 的契约。纯逻辑无需 Robolectric。 */
class BmeBatch175HashBoundaryTest {

    private class ZeroReadStream(private val data: ByteArray, private val zerosBeforeEach: Int) : InputStream() {
        private var pos = 0
        private var zerosLeft = zerosBeforeEach
        // 单字节版供编译与合理语义：先耗零读再逐字节返回；computeSha256 走三参版本不受影响
        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n <= 0) -1 else one[0].toInt() and 0xFF
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (zerosLeft > 0) { zerosLeft--; return 0 }
            zerosLeft = zerosBeforeEach
            if (pos >= data.size) return -1
            val n = minOf(len, data.size - pos)
            System.arraycopy(data, pos, b, off, n)
            pos += n
            return n
        }
    }

    @Test fun zeroReadsDoNotTruncateHash() {
        // 先 3 次零读后给出 abc：摘要必须与一次性 abc 向量一致而非空流摘要
        val bytes = "abc".toByteArray(Charsets.UTF_8)
        val (hex, size) = FileHash.computeSha256(ZeroReadStream(bytes, 3))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
        assertEquals(3L, size)
    }

    @Test fun continuousZeroReadsThrow() {
        val alwaysZero = object : FilterInputStream(ByteArrayInputStream(ByteArray(0))) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        val ex = runCatching { FileHash.computeSha256(alwaysZero) }
        assertTrue(ex.exceptionOrNull() is IOException)
        assertEquals("读取连续返回 0 字节，无法继续计算哈希", ex.exceptionOrNull()!!.message)
    }

    @Test fun intermittentZeroReadsResetCounter() {
        // 每块读前 5 次零读、共两块：零计数在每次实际读后清零，总量不触发上限
        val bytes = "abc".toByteArray(Charsets.UTF_8)
        // 前 2 字节 + 零读 + 余下 1 字节的等价构造：每次 read 请求先耗零读再给 1 字节
        val drip = object : InputStream() {
            private var pos = 0
            private var zeros = 0
            // 单字节版仅需编译通过：委托三参版本逐字节返回
            override fun read(): Int {
                val one = ByteArray(1)
                val n = read(one, 0, 1)
                return if (n <= 0) -1 else one[0].toInt() and 0xFF
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (zeros < 5) { zeros++; return 0 }
                zeros = 0
                if (pos >= bytes.size) return -1
                b[off] = bytes[pos]
                pos++
                return 1
            }
        }
        val (hex, size) = FileHash.computeSha256(drip)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
        assertEquals(3L, size)
    }

    @Test fun zeroReadLimitConstant() {
        assertEquals(1000, FileHash.MAX_CONSECUTIVE_ZERO_READS)
    }

    @Test fun fullReadConsistent() {
        assertTrue(DuplicateFiles.fullReadConsistent(100L, 100L))
        assertFalse(DuplicateFiles.fullReadConsistent(100L, 50L))
        assertFalse(DuplicateFiles.fullReadConsistent(100L, 200L))
        assertFalse(DuplicateFiles.fullReadConsistent(100L, 0L))
        // 枚举长度未知（<=0）放行，空文件排除由 groups 的 size<=0 兜底
        assertTrue(DuplicateFiles.fullReadConsistent(0L, 50L))
        assertTrue(DuplicateFiles.fullReadConsistent(-1L, 0L))
    }
}
