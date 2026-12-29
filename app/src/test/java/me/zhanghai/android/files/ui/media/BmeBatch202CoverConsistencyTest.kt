package me.zhanghai.android.files.ui.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第202批：封面缓存一致性纯逻辑单测（断言手工复算）。
// 保险箱键判定与自定义变体清单与 MediaThumbnails 的 cached 与 clearVault 同源。
class BmeBatch202CoverConsistencyTest {

    @Test fun isVaultCacheKeyByEntrySegment() {
        // 手工复算：自动键 type|key|指纹、自定义键 type|key|custom|哈希，首竖线后即条目键 v: 开头
        assertTrue(CoverCacheKeys.isVaultCacheKey("manga|v:node-1"))
        assertTrue(CoverCacheKeys.isVaultCacheKey("manga|v:node-1|f1:100:2000"))
        assertTrue(CoverCacheKeys.isVaultCacheKey("video|v:node-9|custom|e40c292c"))
        // 本地条目含竖线 v: 子串但条目段以 f: 开头，不误判保险箱
        assertFalse(CoverCacheKeys.isVaultCacheKey("manga|f:/sdcard/a|v:b.zip"))
        assertFalse(CoverCacheKeys.isVaultCacheKey("manga|f:/sdcard/a.zip"))
        assertFalse(CoverCacheKeys.isVaultCacheKey("manga|f:/sdcard/v:weird.zip"))
        // 无竖线与空键不判
        assertFalse(CoverCacheKeys.isVaultCacheKey("manga"))
        assertFalse(CoverCacheKeys.isVaultCacheKey(""))
    }

    @Test fun customVariantsIncludeBareKey() {
        // 手工复算：裸自定义键即唯一变体（哈希键由第132批路径生成，cached 只认哈希键防裸键串图）
        assertEquals(listOf("manga|v:node-1|custom"), CoverCacheKeys.customKeyVariants("v:node-1", "manga"))
        assertEquals(listOf("video|f:/sd/a.mp4|custom"), CoverCacheKeys.customKeyVariants("f:/sd/a.mp4", "video"))
        assertTrue(CoverCacheKeys.isCustomCoverKey("manga|v:node-1|custom", "v:node-1", "manga"))
    }
}
