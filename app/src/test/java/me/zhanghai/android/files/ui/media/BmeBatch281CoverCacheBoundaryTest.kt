package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.reader.ImageDecodeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第281批：手工复算裸键回退门禁、连续失败退避、封面像素预算采样，与新增纯逻辑逐字对账
class BmeBatch281CoverCacheBoundaryTest {

    @Test fun bareAutoKeyOnlyWhenFingerprintEmptyAndMiss() {
        // 指纹非空未命中禁止裸键（文件替换后旧图不串回）；指纹为空（源缺失）允许裸键；已命中不走裸键分支
        assertFalse(CoverCacheKeys.shouldUseBareAutoKey("f1:100:2000", false))
        assertTrue(CoverCacheKeys.shouldUseBareAutoKey("", false))
        assertFalse(CoverCacheKeys.shouldUseBareAutoKey("", true))
        assertFalse(CoverCacheKeys.shouldUseBareAutoKey("f1:100:2000", true))
    }

    @Test fun failureRetryBackoff() {
        // 手工复算：0 次连败 60 秒，1 次 120 秒，2 次 240 秒，3 次 480 秒，4 次达上限 900 秒封顶，超大连败仍封顶，负值钳首次档
        assertEquals(60_000L, CoverCacheKeys.failureRetryMs(0))
        assertEquals(120_000L, CoverCacheKeys.failureRetryMs(1))
        assertEquals(240_000L, CoverCacheKeys.failureRetryMs(2))
        assertEquals(480_000L, CoverCacheKeys.failureRetryMs(3))
        assertEquals(900_000L, CoverCacheKeys.failureRetryMs(4))
        assertEquals(900_000L, CoverCacheKeys.failureRetryMs(30))
        assertEquals(60_000L, CoverCacheKeys.failureRetryMs(-3))
    }

    @Test fun thumbSampleRespectsPixelBudget() {
        // 手工复算：8000x6000 边口径 sample=20? 不取整：maxDim/sample<=420 最小 2 的幂为 32（8000/16=500>420，8000/32=250<=420）
        assertEquals(32, ImageDecodeRules.sampleSize(8000, 6000, 420))
        // 8000x6000=48MP，预算 200000：sample 16 时 500x375=187500<=200000 且边 500>420 不合边口径，取双约束 max(32,16)=32
        assertEquals(32, ImageDecodeRules.sampleSizeForThumb(8000, 6000, 420))
        // 极端长图 420x20000：边口径 sample=1（20000/1>420? 需倍增至 64 才合边）先算边：20000/32=625>420，20000/64=312<=420 故边=64；像素 420*20000=8.4MP，sample 8 时 52x2500=130000<=200000 故像素=8；双约束取 64
        assertEquals(64, ImageDecodeRules.sampleSize(420, 20000, 420))
        assertEquals(64, ImageDecodeRules.sampleSizeForThumb(420, 20000, 420))
        // 小图不采样
        assertEquals(1, ImageDecodeRules.sampleSizeForThumb(300, 200, 420))
        // 损坏尺寸回退 1
        assertEquals(1, ImageDecodeRules.sampleSizeForThumb(0, 100, 420))
        assertEquals(1, ImageDecodeRules.sampleSizeForThumb(100, -5, 420))
    }
}
