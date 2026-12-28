package me.zhanghai.android.files.file

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch191OpenRouteTest {

    @Test fun weakMimeFallback() {
        // 通用二进制弱 MIME 回系统打开方式；强 MIME（含大小写归一）不回退
        assertTrue(OpenRouteRules191.shouldFallbackToChooser("application/octet-stream"))
        assertTrue(OpenRouteRules191.shouldFallbackToChooser("Application/Octet-Stream"))
        assertFalse(OpenRouteRules191.shouldFallbackToChooser("text/plain"))
        assertFalse(OpenRouteRules191.shouldFallbackToChooser("video/mp4"))
        assertFalse(OpenRouteRules191.shouldFallbackToChooser("image/png"))
    }

    @Test fun tsRouteAndPdfExtension() {
        // ts 文本仅当 typescript MIME；视频 MIME 的 ts 不按文本；pdf 扩展名大小写不敏感
        assertTrue(OpenRouteRules191.isTsTextRoute("ts", "application/typescript"))
        assertFalse(OpenRouteRules191.isTsTextRoute("ts", "video/mp2t"))
        assertFalse(OpenRouteRules191.isTsTextRoute("tsx", "application/typescript"))
        assertTrue(OpenRouteRules191.pdfByExtension("pdf"))
        assertTrue(OpenRouteRules191.pdfByExtension("PDF"))
        assertFalse(OpenRouteRules191.pdfByExtension("pd"))
    }
}
