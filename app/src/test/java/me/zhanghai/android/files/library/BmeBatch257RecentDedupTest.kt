package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch257RecentDedupTest {

    private fun prog(key: String, updatedAt: Long): MediaProgress =
        MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = key, value = 1L, extra = null, updatedAt = updatedAt)

    @Test fun recentExcludingContinuingDedupsOverlap() {
        val recent = listOf(prog("f:a", 300L), prog("f:b", 200L), prog("f:c", 100L))
        // continuing 已含 a 时最近专区整表剔除 a，顺序仍按原最近倒序
        assertEquals(listOf("f:b", "f:c"), MediaLibraryQuery.recentExcludingContinuing(recent, setOf("f:a")).map { it.key })
        // 空排除集回退原最近口径
        assertEquals(listOf("f:a", "f:b", "f:c"), MediaLibraryQuery.recentExcludingContinuing(recent, emptySet()).map { it.key })
        // 全排除后为空专区，界面整区不渲染
        assertTrue(MediaLibraryQuery.recentExcludingContinuing(recent, setOf("f:a", "f:b", "f:c")).isEmpty())
        // 未命中排除不影响顺序与内容
        assertEquals(listOf("f:a", "f:b", "f:c"), MediaLibraryQuery.recentExcludingContinuing(recent, setOf("f:z")).map { it.key })
        // 空最近列表保持空
        assertTrue(MediaLibraryQuery.recentExcludingContinuing(emptyList(), setOf("f:a")).isEmpty())
    }
}
