package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch404ChooserTitleTest {
    @Test fun chooserTitleFallbackAndPassThrough() {
        assertEquals("打开方式", ShareAccessRules.chooserTitle404(null, 1))
        assertEquals("打开方式", ShareAccessRules.chooserTitle404("", 1))
        assertEquals("照片.jpg", ShareAccessRules.chooserTitle404("照片.jpg", 1))
        assertEquals("照片.jpg 等3 个文件", ShareAccessRules.chooserTitle404("照片.jpg", 3))
    }
    @Test fun chooserTitleTruncatesLongNameKeepingExt() {
        val title = ShareAccessRules.chooserTitle404("abcdefghijklmnopqrstuvwxyzabcd.txt", 1)
        assertEquals(24, title.length)
        assertTrue(title.endsWith(".txt"))
        assertTrue(title.contains("…"))
        val noExt = ShareAccessRules.chooserTitle404("abcdefghijklmnopqrstuvwxyzabcd", 1)
        assertEquals(24, noExt.length)
        assertTrue(noExt.endsWith("…"))
    }
}
