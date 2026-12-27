package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch95ImageDecodeTest {

    @Test fun sampleSize() {
        // 手工：2 的幂倍增至 maxDim/sample <= maxEdge（整数除法）。上限常量 2400/420/2048。
        assertEquals(2400, ImageDecodeRules.MAX_PAGE_EDGE_PX)
        assertEquals(420, ImageDecodeRules.MAX_THUMB_EDGE_PX)
        assertEquals(2048, ImageDecodeRules.MAX_PREVIEW_EDGE_PX)
        assertEquals(1, ImageDecodeRules.MIN_SAMPLE)
        // 8000x6000 上限2400：8000>2400->2(4000>2400)->4(2000<=2400)=4
        assertEquals(4, ImageDecodeRules.sampleSize(8000, 6000, 2400))
        // 2400x1800 上限2400：2400<=2400 不采样
        assertEquals(1, ImageDecodeRules.sampleSize(2400, 1800, 2400))
        // 2401 长边：2401>2400->2，2401/2=1200<=2400 ->2
        assertEquals(2, ImageDecodeRules.sampleSize(2401, 10, 2400))
        // 封面 420：4000x3000：4000>420->2(2000)->4(1000)->8(500>420)->16(250<=420)=16
        assertEquals(16, ImageDecodeRules.sampleSize(4000, 3000, 420))
        // 封面 420：420x420 不采样；421 长边 ->2（210<=420）
        assertEquals(1, ImageDecodeRules.sampleSize(420, 420, 420))
        assertEquals(2, ImageDecodeRules.sampleSize(421, 100, 420))
        // 预览 2048：8192 长边：8192>2048->2(4096>2048)->4(2048<=2048)=4
        assertEquals(4, ImageDecodeRules.sampleSize(8192, 100, 2048))
        // 尺寸<=0 回退 1；maxEdge<=0 钳到1。
        // maxEdge=0 与=1 同口径（钳到1）：100 倍增至 64（100/64=1<=1）。
        assertEquals(1, ImageDecodeRules.sampleSize(0, 100, 2400))
        assertEquals(1, ImageDecodeRules.sampleSize(100, 0, 2400))
        assertEquals(1, ImageDecodeRules.sampleSize(-5, 100, 2400))
        assertEquals(64, ImageDecodeRules.sampleSize(100, 100, 0))
        assertEquals(64, ImageDecodeRules.sampleSize(100, 100, 1))
    }

    @Test fun sampledSizeAndBytes() {
        // 手工：sampledSize 整数除向下至少1。decodedBytes=宽*高*4 (Long)。
        assertEquals(2000 to 1500, ImageDecodeRules.sampledSize(8000, 6000, 4))
        assertEquals(1 to 1, ImageDecodeRules.sampledSize(3, 2, 4))
        assertEquals(100 to 100, ImageDecodeRules.sampledSize(100, 100, 0))
        // 2000*1500*4 = 12,000,000
        assertEquals(12000000L, ImageDecodeRules.decodedBytes(8000, 6000, 4))
        // 250*187*4：sampledSize(4000,3000,16)=250x187（375/2? 3000/16=187向下）-> 250*187*4=187000
        assertEquals(250 to 187, ImageDecodeRules.sampledSize(4000, 3000, 16))
        assertEquals(187000L, ImageDecodeRules.decodedBytes(4000, 3000, 16))
        // 1x1 最小 4 字节
        assertEquals(4L, ImageDecodeRules.decodedBytes(3, 2, 4))
    }

    @Test fun withinEdge() {
        assertTrue(ImageDecodeRules.withinEdge(8000, 6000, 2400))
        assertTrue(ImageDecodeRules.withinEdge(2400, 1800, 2400))
        assertTrue(ImageDecodeRules.withinEdge(4000, 3000, 420))
        assertFalse(ImageDecodeRules.withinEdge(0, 100, 2400))
        assertFalse(ImageDecodeRules.withinEdge(100, 0, 420))
        // maxEdge=0 钳1：采样后 sampled 尺寸 0->至少1，max=1<=1 为 true（与 sampleSize 钳制口径一致）。
        assertTrue(ImageDecodeRules.withinEdge(100, 100, 0))
    }
}
