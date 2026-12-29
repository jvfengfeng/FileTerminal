package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第214批：媒体库详情筛选恢复纯逻辑单测（断言手工复算）。 */
class BmeBatch214SearchFilterRestoreTest {

    @Test fun stateFilterRestore() {
        // 合法枚举名原样；旧名、空、null 回 ALL 不崩
        assertEquals(MediaStateFilter.UNREAD, MediaLibraryQuery.restoreStateFilter("UNREAD"))
        assertEquals(MediaStateFilter.FAVORITES, MediaLibraryQuery.restoreStateFilter("FAVORITES"))
        assertEquals(MediaStateFilter.ALL, MediaLibraryQuery.restoreStateFilter("ALL"))
        assertEquals(MediaStateFilter.ALL, MediaLibraryQuery.restoreStateFilter("OLD_NAME"))
        assertEquals(MediaStateFilter.ALL, MediaLibraryQuery.restoreStateFilter(""))
        assertEquals(MediaStateFilter.ALL, MediaLibraryQuery.restoreStateFilter(null))
        assertEquals("READING", MediaLibraryQuery.filterStatePrefName(MediaStateFilter.READING))
    }

    @Test fun tagSelectionRestore() {
        // 规范化去空白转小写去重；空白与 null 丢弃；空集表示不过滤
        assertEquals(setOf("a", "b"), TagFilter.normalizeSelection(listOf(" A ", "b", "a", "", null)))
        assertEquals(emptySet<String>(), TagFilter.normalizeSelection(null))
        assertEquals(emptySet<String>(), TagFilter.normalizeSelection(listOf("  ")))
        assertFalse(TagFilter.isActive(emptyList()))
        assertTrue(TagFilter.isActive(listOf("x")))
    }
}
