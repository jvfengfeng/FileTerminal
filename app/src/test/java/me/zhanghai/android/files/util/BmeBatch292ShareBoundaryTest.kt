package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch292ShareBoundaryTest {

    @Test fun shareTitleSingleAndMulti() {
        // 手工核算：单文件用文件名原样；多文件首名加「 等N 个文件」；空名返空不伪造
        assertEquals("照片.jpg", ShareAccessRules.shareTitle("照片.jpg", 1))
        assertEquals("照片.jpg 等3 个文件", ShareAccessRules.shareTitle("照片.jpg", 3))
        assertEquals("", ShareAccessRules.shareTitle(null, 1))
        assertEquals("", ShareAccessRules.shareTitle("", 0))
    }

    @Test fun shareTitleSanitizesControlAndTruncates() {
        // 手工核算：换行与控制字符折为空格且标题单行；超 24 字保留前 23 字加省略号共 24 字
        val dirty = ShareAccessRules.shareTitle("a\nb\tc.txt", 1)
        assertTrue(!dirty.contains("\n"))
        assertEquals("a b c.txt", dirty)
        val longName = "abcdefghijklmnopqrstuvwx" + "yz"
        assertEquals(26, longName.length)
        val cut = ShareAccessRules.shareTitle(longName, 1)
        assertEquals(24, cut.length)
        assertTrue(cut.endsWith("…"))
        assertEquals(24, ShareAccessRules.SHARE_TITLE_MAX_CHARS)
    }
}
