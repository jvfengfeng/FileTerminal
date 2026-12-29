package me.zhanghai.android.files.ui.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第132批：封面/缩略图边界纯逻辑单测（FNV-1a 手工复算、指纹新格式、自定义哈希键）。 */
class BmeBatch132CoverBoundaryTest {

    @Test fun shortHashFnv1a() {
        // FNV-1a 32: offset 2166136261 (0x811c9dc5), prime 16777619 (0x01000193)
        assertEquals("811c9dc5", CoverCacheKeys.shortHash(ByteArray(0)))
        // 'a'=0x61: (0x811c9dc5 xor 0x61)=0x811c9da4; *0x01000193 mod 2^32 = 0xe40c292c
        assertEquals("e40c292c", CoverCacheKeys.shortHash(byteArrayOf(0x61)))
        // 空图字节与单字节结果须不同（键不碰撞）
        assertFalse(CoverCacheKeys.shortHash(ByteArray(0)) == CoverCacheKeys.shortHash(byteArrayOf(0)))
    }

    @Test fun fingerprintPrefixed() {
        assertEquals("f1:100:2000", CoverCacheKeys.fingerprint(100L, 2000L))
        assertEquals("f1:-1:-1", CoverCacheKeys.fingerprint(-5L, -9L))
        assertEquals("f1:0:0", CoverCacheKeys.fingerprint(0L, 0L))
        assertTrue(CoverCacheKeys.isFingerprinted("f1:100:2000"))
        assertFalse(CoverCacheKeys.isFingerprinted("100:2000"))
        assertFalse(CoverCacheKeys.isFingerprinted(""))
        assertEquals("manga|f:/sd/a.zip|f1:100:2000", CoverCacheKeys.autoKey("f:/sd/a.zip", "manga", CoverCacheKeys.fingerprint(100L, 2000L)))
        assertEquals("manga|f:/sd/a.zip", CoverCacheKeys.autoKey("f:/sd/a.zip", "manga", ""))
        // 空指纹回退基础键不变（既有 Batch112 口径）
        assertEquals(listOf("manga|f:/sd/a.zip"), CoverCacheKeys.keysToInvalidateOnRefresh("f:/sd/a.zip", "manga"))
    }

    @Test fun customKeyWithHash() {
        val key = "v:node-1"; val type = "manga"
        val exact = CoverCacheKeys.customKey(key, type)
        val hashed = CoverCacheKeys.customKey(key, type, "e40c292c")
        assertEquals("manga|v:node-1|custom", exact)
        assertEquals("manga|v:node-1|custom|e40c292c", hashed)
        assertEquals(exact, CoverCacheKeys.customKey(key, type, ""))
        assertTrue(CoverCacheKeys.isCustomCoverKey(exact, key, type))
        assertTrue(CoverCacheKeys.isCustomCoverKey(hashed, key, type))
        assertFalse(CoverCacheKeys.isCustomCoverKey("manga|v:node-1|f1:1:2", key, type))
        assertFalse(CoverCacheKeys.isCustomCoverKey("manga|v:node-2|custom|e40c292c", key, type))
        // 换图哈希不同 -> 键不同，杜绝旧图命中
        assertFalse(CoverCacheKeys.customKey(key, type, "e40c292c") == CoverCacheKeys.customKey(key, type, "811c9dc5"))
        // 第215批口径变更：isCustomKey 改认含内容哈希的自定义变体（刷新时保留），
        // 旧断言哈希变体不属自定义封面随口径变更废弃，改为认哈希变体，不改生产判定逻辑
        assertTrue(CoverCacheKeys.isCustomKey(exact, key, type))
        assertTrue(CoverCacheKeys.isCustomKey(hashed, key, type))
    }
}
