package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.library.CoverFileNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第312批：手工复算失败账本淘汰阈值、旧指纹键前缀与孤儿封面文件名判定，与新增纯逻辑逐字对账
class BmeBatch312CoverCacheBoundaryTest {

    @Test fun failureTrackEvictionThreshold() {
        // 手工核算：账本上限 512 键，511 未触发、512 与超上限触发、0 未触发
        assertEquals(512, CoverCacheKeys.FAILED_TRACK_MAX_KEYS)
        assertFalse(CoverCacheKeys.shouldEvictOldestFailure(0))
        assertFalse(CoverCacheKeys.shouldEvictOldestFailure(511))
        assertTrue(CoverCacheKeys.shouldEvictOldestFailure(512))
        assertTrue(CoverCacheKeys.shouldEvictOldestFailure(900))
        // 退避档位回归（第281批口径）：0 次 60 秒、1 次 120 秒
        assertEquals(60_000L, CoverCacheKeys.failureRetryMs(0))
        assertEquals(120_000L, CoverCacheKeys.failureRetryMs(1))
    }

    @Test fun staleFingerprintPrefixMatchesOldVariantsOnly() {
        // 手工核算：自动键前缀为 type|key|，旧指纹变体命中该前缀，自定义变体不属自动键清理范围，当前键靠显式排除保留
        val prefix = CoverCacheKeys.autoKeyPrefix("f:/a.mp4", "video")
        assertEquals("video|f:/a.mp4|", prefix)
        assertTrue("video|f:/a.mp4|f1:100:2000".startsWith(prefix))
        assertTrue("video|f:/a.mp4|f1:200:3000".startsWith(prefix))
        assertFalse("video|f:/b.mp4|f1:100:2000".startsWith(prefix))
        assertFalse("manga|f:/a.mp4|f1:100:2000".startsWith(prefix))
        // 自定义键同前缀但由 isCustomCoverKey 排除（调用方条件），此处仅对账归属判定本身
        assertTrue(CoverCacheKeys.isCustomCoverKey("video|f:/a.mp4|custom|abcd1234", "f:/a.mp4", "video"))
        // 本地含竖线路径条目：前缀按完整键拼接，后段文件名含竖线不影响归属起点判定
        val vPrefix = CoverCacheKeys.autoKeyPrefix("v:node-1", "manga")
        assertTrue("manga|v:node-1|f1:10:20".startsWith(vPrefix))
        assertFalse("manga|v:node-1x|f1:10:20".startsWith(vPrefix))
    }

    @Test fun orphanCoverFileNameManual() {
        // 手工核算：存活集合内不孤儿、集合外孤儿、空集合全孤儿、同名不同目录前缀按裸文件名比对由调用方先取尾段
        val live = setOf("cover_a.jpg", "cover_b.enc")
        assertFalse(CoverFileNames.isOrphanCoverFileName("cover_a.jpg", live))
        assertTrue(CoverFileNames.isOrphanCoverFileName("cover_old.jpg", live))
        assertTrue(CoverFileNames.isOrphanCoverFileName("cover_a.jpg", emptySet()))
        assertEquals("cover_f__a_mp4_" + CoverFileNames.shortHash("f:/a.mp4") + ".jpg", CoverFileNames.coverFileName("f:/a.mp4"))
    }
}
