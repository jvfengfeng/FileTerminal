package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第399批 设置页存储与缓存清理 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch399CacheUiTest {

    private fun stats(): List<CacheUsage.Stat> = listOf(
        CacheUsage.Stat(CacheUsage.Category.MANGA, 2048L, 3),
        CacheUsage.Stat(CacheUsage.Category.OPEN_CACHE, 1024L, 2),
        CacheUsage.Stat(CacheUsage.Category.OTHER, 0L, 0)
    )

    @Test fun totalLine() {
        // 合计字节 3072 = 3.0 KB，文件数 5：与既有合计行逐字一致共17字
        assertEquals("合计 3.0 KB · 5 个文件", CacheUsage.totalLine399(stats()))
        assertEquals(17, CacheUsage.totalLine399(stats()).length)
        // 零值档：0 B · 0 个文件共14字（弹窗在非忙时合法显示）
        val zero = CacheUsage.totalLine399(listOf(CacheUsage.Stat(CacheUsage.Category.OTHER, 0L, 0)))
        assertEquals("合计 0 B · 0 个文件", zero)
        assertEquals(14, zero.length)
    }

    @Test fun statusLine() {
        // 统计中（忙且无统计）与清理中（忙且有统计）分行不双报，空闲回空串不显行
        assertEquals("正在统计缓存…", CacheUsage.statusLine399(true, false))
        assertEquals(7, CacheUsage.statusLine399(true, false).length)
        assertEquals("正在清理缓存…", CacheUsage.statusLine399(true, true))
        assertEquals(7, CacheUsage.statusLine399(true, true).length)
        assertEquals("", CacheUsage.statusLine399(false, true))
        assertEquals("", CacheUsage.statusLine399(false, false))
    }

    @Test fun allClearEnabled() {
        assertTrue(CacheUsage.allClearEnabled399(false, stats()))
        assertFalse(CacheUsage.allClearEnabled399(true, stats()))
        // 空缓存禁用全部清理（单类清理原已按 bytes>0 禁用，此处同口径收口）
        assertFalse(CacheUsage.allClearEnabled399(false, listOf(CacheUsage.Stat(CacheUsage.Category.OTHER, 0L, 0))))
        assertFalse(CacheUsage.allClearEnabled399(false, emptyList()))
    }
}
