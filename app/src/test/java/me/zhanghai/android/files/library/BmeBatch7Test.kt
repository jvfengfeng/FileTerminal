package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoScreenshot
import me.zhanghai.android.files.ui.reader.ReaderThemePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch7Test {

    // ---- 任务1 多标签 AND 筛选纯逻辑 ----
    private fun itemOf(vararg tags: String) = tags.toList()

    @Test fun tagFilterAndSemantics() {
        val items = listOf(
            itemOf("a", "b", "c"),
            itemOf("a", "b"),
            itemOf("a"),
            itemOf("b", "c"),
            itemOf()
        )
        // 选 a+b：只有同时含 a 与 b 的前两项
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("a", "b")),
            TagFilter.filter(items, { it }, listOf("a", "b"))
        )
        // 单标签
        assertEquals(3, TagFilter.filter(items, { it }, listOf("a")).size)
        // 空选不过滤
        assertEquals(items, TagFilter.filter(items, { it }, emptyList()))
        assertEquals(items, TagFilter.filter(items, { it }, null))
        // 大小写/空白规范化
        assertTrue(TagFilter.matchesAll(listOf("A", " B "), listOf("a", "b")))
        assertFalse(TagFilter.matchesAll(listOf("a"), listOf("a", "b")))
        assertTrue(TagFilter.matchesAll(listOf("a"), emptyList()))
    }

    @Test fun tagFilterNormalizeToggleActive() {
        assertEquals("abc", TagFilter.normalize("  AbC "))
        assertEquals("", TagFilter.normalize(null))
        assertEquals(setOf("a", "b"), TagFilter.normalizeSelection(listOf("A", " a ", "b", "", null)))
        assertEquals(emptySet<String>(), TagFilter.normalizeSelection(null))
        val sel = setOf("a")
        // toggle 输出已规范化为小写：加入 "B" 得到 {a, b}
        assertEquals(setOf("a", "b"), TagFilter.toggle(sel, "B"))
        assertEquals(emptySet<String>(), TagFilter.toggle(sel, "a"))
        assertEquals(sel, TagFilter.toggle(sel, "  "))
        assertTrue(TagFilter.isActive(listOf("a")))
        assertFalse(TagFilter.isActive(listOf(" ", null)))
        assertFalse(TagFilter.isActive(null))
    }

    @Test fun tagFilterWithQueryEntry() {
        val entries = listOf("x", "y", "z").map { k ->
            MediaEntry(
                MediaItem(key = "f:/" + k, type = "novel", title = k, addedAt = 0L, tags = when (k) { "x" -> listOf("a", "b"); "y" -> listOf("b"); else -> listOf("a", "b", "c") }),
                null
            )
        }
        val r = MediaLibraryQuery.filterByTags(entries, listOf("a", "b"))
        assertEquals(listOf("x", "z"), r.map { it.item.key.substringAfterLast('/') })
        assertEquals(3, MediaLibraryQuery.filterByTags(entries, emptyList()).size)
    }

    // ---- 任务2 本地视频截图策略纯逻辑 ----
    @Test fun videoScreenshotOnlyLocal() {
        assertTrue(VideoScreenshot.canScreenshot("f:/sdcard/a.mp4"))
        assertFalse(VideoScreenshot.canScreenshot("v:node-1"))
        assertFalse(VideoScreenshot.canScreenshot(null))
        assertFalse(VideoScreenshot.canScreenshot(""))
        assertTrue(VideoScreenshot.isVaultKey("v:node-1"))
        assertFalse(VideoScreenshot.isVaultKey("f:/a.mp4"))
    }

    @Test fun videoScreenshotNames() {
        assertEquals("我的视频_1500.jpg", VideoScreenshot.displayName("我的视频", 1500L))
        assertEquals("视频截图_0.jpg", VideoScreenshot.displayName("", 0L))
        assertEquals("视频截图_0.jpg", VideoScreenshot.displayName(null, -5L))
        assertFalse(VideoScreenshot.sanitizeBase("a/b:c*d").contains("/"))
        assertFalse(VideoScreenshot.sanitizeBase("a/b:c*d").contains(":"))
        assertEquals(40, VideoScreenshot.sanitizeBase("x".repeat(100)).length)
    }

    // ---- 任务3 小说阅读背景主题恢复纯逻辑 ----
    @Test fun readerThemeRestoreClamps() {
        assertEquals(0, ReaderThemePrefs.restoreIndex(0, 5))
        assertEquals(4, ReaderThemePrefs.restoreIndex(4, 5))
        assertEquals(4, ReaderThemePrefs.restoreIndex(99, 5))
        assertEquals(0, ReaderThemePrefs.restoreIndex(-1, 5))
        assertEquals(0, ReaderThemePrefs.restoreIndex(3, 0))
        assertEquals(0, ReaderThemePrefs.restoreIndex(3, -2))
        assertEquals("theme", ReaderThemePrefs.PREF_THEME)
        assertEquals(0, ReaderThemePrefs.DEFAULT_THEME)
        assertTrue(ReaderThemePrefs.isValidIndex(2, 5))
        assertFalse(ReaderThemePrefs.isValidIndex(5, 5))
        assertFalse(ReaderThemePrefs.isValidIndex(0, 0))
    }
}
