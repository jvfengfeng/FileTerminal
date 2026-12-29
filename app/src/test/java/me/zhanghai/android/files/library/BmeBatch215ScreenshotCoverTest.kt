package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.media.CoverCacheKeys
import me.zhanghai.android.files.ui.player.VideoScreenshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第215批：视频截图命名与编码判定、封面文件名防碰撞、刷新保留自定义哈希键纯逻辑单测（断言手工复算）。 */
class BmeBatch215ScreenshotCoverTest {

    @Test fun screenshotSequenceAndEncode() {
        // 无序号与旧版口径逐值不变；序号入名防同名覆盖；负序号与零不加尾缀
        assertEquals("我的视频_1500.jpg", VideoScreenshot.displayName("我的视频", 1500L))
        assertEquals("我的视频_1500_1.jpg", VideoScreenshot.displayName("我的视频", 1500L, 1))
        assertEquals("我的视频_1500_2.jpg", VideoScreenshot.displayName("我的视频", 1500L, 2))
        assertEquals("视频截图_0_3.jpg", VideoScreenshot.displayName(null, -5L, 3))
        // 净化仅把非法字符斜杠替换为下划线，标题字母原样保留：a/b 净化为 a_b，手算断言据实
        assertEquals("a_b_0.jpg", VideoScreenshot.displayName("a/b", 0L, 0))
        assertTrue(VideoScreenshot.isEncodeSuccess(true))
        assertFalse(VideoScreenshot.isEncodeSuccess(false))
        // 保险箱键仍禁截图，本地键放行
        assertFalse(VideoScreenshot.canScreenshot("v:node-1"))
        assertTrue(VideoScreenshot.canScreenshot("f:/a.mp4"))
    }

    @Test fun coverFileNameCollisionSafe() {
        // 净化后同名的两键靠原始键短哈希区分，文件名不再相同
        assertEquals("759482e1", CoverFileNames.shortHash("f:/a/b.mp4"))
        assertEquals("3f836871", CoverFileNames.shortHash("f:/a_b.mp4"))
        val a = CoverFileNames.coverFileName("f:/a/b.mp4")
        val b = CoverFileNames.coverFileName("f:/a_b.mp4")
        assertFalse(a == b)
        assertEquals("cover_f__a_b.mp4_759482e1.jpg", a)
        assertEquals("cover_f__a_b.mp4_3f836871.jpg", b)
        // 保险箱键密文后缀不变
        assertEquals("cover_v_node-1_0db2bbdf.enc", CoverFileNames.coverFileName("v:node-1"))
    }

    @Test fun refreshKeepsCustomHashVariant() {
        val key = "f:/a.mp4"
        val type = "video"
        val bare = CoverCacheKeys.customKey(key, type)
        val hashed = CoverCacheKeys.customKey(key, type, "abcd1234")
        val autoFp = CoverCacheKeys.autoKey(key, type, "f1:10:20")
        // 自定义裸键与哈希变体均属自定义封面，刷新保留；指纹自动键不属自定义，刷新清除
        assertTrue(CoverCacheKeys.isCustomKey(bare, key, type))
        assertTrue(CoverCacheKeys.isCustomKey(hashed, key, type))
        assertFalse(CoverCacheKeys.isCustomKey(autoFp, key, type))
        assertEquals(listOf(CoverCacheKeys.autoKey(key, type)), CoverCacheKeys.keysToInvalidateOnRefresh(key, type))
    }
}
