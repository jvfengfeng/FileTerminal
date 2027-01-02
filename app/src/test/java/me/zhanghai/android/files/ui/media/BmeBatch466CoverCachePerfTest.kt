package me.zhanghai.android.files.ui.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第466批：手工复算自定义封面签名复用门禁、签名账本淘汰阈值与并发去重条纹下标，与新增纯逻辑逐字对账
class BmeBatch466CoverCachePerfTest {

    @Test fun customCoverSignature466() {
        assertEquals("123:456", CoverCacheKeys.customCoverSignature466(123L, 456L))
        assertEquals("-1:-1", CoverCacheKeys.customCoverSignature466(-5L, -9L))
        assertEquals("0:0", CoverCacheKeys.customCoverSignature466(0L, 0L))
    }

    @Test fun canReuseCachedCustomHash466() {
        assertTrue(CoverCacheKeys.canReuseCachedCustomHash466("123:456", "123:456", "video|f:/a.mp4|custom|abcd1234"))
        assertFalse(CoverCacheKeys.canReuseCachedCustomHash466("", "123:456", "video|f:/a.mp4|custom|abcd1234"))
        assertFalse(CoverCacheKeys.canReuseCachedCustomHash466("123:456", "124:456", "video|f:/a.mp4|custom|abcd1234"))
        assertFalse(CoverCacheKeys.canReuseCachedCustomHash466("123:456", "123:456", ""))
        assertFalse(CoverCacheKeys.canReuseCachedCustomHash466("123:456", "", "video|f:/a.mp4|custom|abcd1234"))
    }

    @Test fun customSigTrackEvictionThreshold466() {
        assertEquals(512, CoverCacheKeys.CUSTOM_SIG_TRACK_MAX_KEYS_466)
        assertFalse(CoverCacheKeys.shouldEvictOldestCustomSig466(0))
        assertFalse(CoverCacheKeys.shouldEvictOldestCustomSig466(511))
        assertTrue(CoverCacheKeys.shouldEvictOldestCustomSig466(512))
        assertTrue(CoverCacheKeys.shouldEvictOldestCustomSig466(900))
    }

    @Test fun stripeIndexDeterministicAndClamped466() {
        val a = CoverCacheKeys.stripeIndexFor466("video|f:/a.mp4", 32)
        val b = CoverCacheKeys.stripeIndexFor466("video|f:/a.mp4", 32)
        assertEquals(a, b)
        assertTrue(a in 0 until 32)
        assertEquals(0, CoverCacheKeys.stripeIndexFor466("anything", 1))
        assertEquals(0, CoverCacheKeys.stripeIndexFor466("anything", 0))
        assertEquals(0, CoverCacheKeys.stripeIndexFor466("anything", -7))
    }

    @Test fun existingCacheKeyRegression466() {
        assertEquals(60_000L, CoverCacheKeys.failureRetryMs(0))
        assertFalse(CoverCacheKeys.shouldEvictOldestFailure(511))
        assertTrue(CoverCacheKeys.isVaultCacheKey("video|v:node-1|custom|abcd1234"))
        assertFalse(CoverCacheKeys.isVaultCacheKey("video|f:/a|v:foo.mp4"))
    }
}
