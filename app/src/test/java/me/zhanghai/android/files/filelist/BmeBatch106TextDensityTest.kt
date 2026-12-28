package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch106TextDensityTest {

    @Test fun descriptionFiltersBlankSegments() {
        // 两段皆有：正常拼接不重复分隔符
        assertEquals("2024-01-02 · 1.2 MB", FileItemDescription.join(listOf("2024-01-02", "1.2 MB"), " · "))
        // 时间为空（未知时间格式空串）：只剩大小，无悬空分隔符
        assertEquals("1.2 MB", FileItemDescription.join(listOf("", "1.2 MB"), " · "))
        // 大小为空：只剩时间
        assertEquals("2024-01-02", FileItemDescription.join(listOf("2024-01-02", "  "), " · "))
        // 皆空：空串（行内 descriptionText 显示空，不出现「 · 」）
        assertEquals("", FileItemDescription.join(listOf("", ""), " · "))
    }

    @Test fun descriptionTrimsSegments() {
        assertEquals("a · b", FileItemDescription.join(listOf(" a ", " b "), " · "))
    }

    @Test fun cardBottomLineHiddenWhenEmpty() {
        // 与智能列表卡片渲染同口径：无收藏/进度/累计 -> 不渲染底部行（原每卡空占一行）
        assertFalse(me.zhanghai.android.files.library.CardInfoDedup.hasBottomLine(false, null, 0L))
        assertFalse(me.zhanghai.android.files.library.CardInfoDedup.hasBottomLine(false, "  ", 0L))
        assertTrue(me.zhanghai.android.files.library.CardInfoDedup.hasBottomLine(true, null, 0L))
        assertTrue(me.zhanghai.android.files.library.CardInfoDedup.hasBottomLine(false, "第3章", 0L))
    }

    @Test fun sizeUnitsWithinAppAreBinaryKbOnly() {
        // 应用内 KB/MB 均为 1024 进制（MediaSize/CacheUsage/FileHash 同口径），无 KiB 字样混用
        assertEquals("1.0 KB", me.zhanghai.android.files.library.MediaSize.formatBytes(1024L))
        assertEquals("1.0 KB", me.zhanghai.android.files.library.CacheUsage.format(1024L))
    }
}
