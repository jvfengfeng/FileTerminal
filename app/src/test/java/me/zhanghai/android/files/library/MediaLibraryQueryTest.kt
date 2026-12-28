package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLibraryQueryTest {

    private fun item(key: String, title: String, addedAt: Long, favorite: Boolean = false, read: Boolean? = null) =
        MediaItem(key = "v:" + key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = addedAt, favorite = favorite, readOverride = read)

    private fun prog(key: String, value: Long, total: Long, updatedAt: Long = 0) =
        MediaProgress(key = "v:" + key, type = MediaLibrary.TYPE_NOVEL, title = key, value = value, extra = null, updatedAt = updatedAt, total = total)

    @Test fun percentKnownAndUnknown() {
        assertEquals(50, MediaEntry(item("a", "A", 1), prog("a", 5, 10)).percent)
        assertNull(MediaEntry(item("a", "A", 1), prog("a", 5, 0)).percent)
        assertNull(MediaEntry(item("a", "A", 1), null).percent)
        // 超出总量时钳制到 100
        assertEquals(100, MediaEntry(item("a", "A", 1), prog("a", 15, 10)).percent)
    }

    @Test fun readStateManualOverrideWins() {
        val finished = MediaEntry(item("a", "A", 1, read = true), prog("a", 1, 10))
        assertEquals(MediaReadState.FINISHED, finished.readState)
        val unread = MediaEntry(item("a", "A", 1, read = false), prog("a", 9, 10))
        assertEquals(MediaReadState.UNREAD, unread.readState)
    }

    @Test fun readStateAutoByPercent() {
        assertEquals(MediaReadState.UNREAD, MediaEntry(item("a", "A", 1), null).readState)
        assertEquals(MediaReadState.UNREAD, MediaEntry(item("a", "A", 1), prog("a", 0, 10)).readState)
        assertEquals(MediaReadState.READING, MediaEntry(item("a", "A", 1), prog("a", 5, 10)).readState)
        assertEquals(MediaReadState.FINISHED, MediaEntry(item("a", "A", 1), prog("a", 10, 10)).readState)
        // 总量未知但看过进度：进行中
        assertEquals(MediaReadState.READING, MediaEntry(item("a", "A", 1), prog("a", 3, 0)).readState)
    }

    @Test fun searchMultiTokenCaseInsensitive() {
        val entries = listOf(
            MediaEntry(item("1", "The Dark Tower", 1), null),
            MediaEntry(item("2", "dark souls", 2), null),
            MediaEntry(item("3", "Bright", 3), null)
        )
        assertEquals(listOf("v:1", "v:2"), MediaLibraryQuery.search(entries, "DARK").map { it.item.key })
        assertEquals(listOf("v:1"), MediaLibraryQuery.search(entries, "dark tower").map { it.item.key })
        assertEquals(entries, MediaLibraryQuery.search(entries, "  "))
        assertTrue(MediaLibraryQuery.search(entries, "zzz").isEmpty())
    }

    @Test fun sortOrders() {
        val entries = listOf(
            MediaEntry(item("b", "Beta", 200), prog("b", 1, 10, 100)),
            MediaEntry(item("a", "alpha", 300), prog("a", 9, 10, 50)),
            MediaEntry(item("c", "Gamma", 100), null)
        )
        assertEquals(listOf("v:a", "v:b", "v:c"), MediaLibraryQuery.sort(entries, MediaSortOrder.ADDED_DESC).map { it.item.key })
        assertEquals(listOf("v:a", "v:b", "v:c"), MediaLibraryQuery.sort(entries, MediaSortOrder.TITLE_ASC).map { it.item.key })
        assertEquals(listOf("v:b", "v:a", "v:c"), MediaLibraryQuery.sort(entries, MediaSortOrder.PROGRESS_RECENT).map { it.item.key })
        assertEquals(listOf("v:a", "v:b", "v:c"), MediaLibraryQuery.sort(entries, MediaSortOrder.PROGRESS_PERCENT).map { it.item.key })
    }

    @Test fun continueWatchingExcludesFinishedAndUnread() {
        val entries = listOf(
            MediaEntry(item("done", "Done", 1), prog("done", 10, 10, 500)),
            MediaEntry(item("mid", "Mid", 1), prog("mid", 5, 10, 100)),
            MediaEntry(item("fresh", "Fresh", 1), null),
            MediaEntry(item("manual", "Manual", 1, read = true), prog("manual", 5, 10, 999))
        )
        assertEquals(listOf("v:mid"), MediaLibraryQuery.continueWatching(entries).map { it.item.key })
    }

    @Test fun statsCounts() {
        val entries = listOf(
            MediaEntry(item("u", "U", 1), null),
            MediaEntry(item("r", "R", 1, favorite = true), prog("r", 1, 4)),
            MediaEntry(item("f", "F", 1), prog("f", 4, 4)),
            MediaEntry(item("n", "N", 1), prog("n", 1, 0))
        )
        val s = MediaLibraryQuery.stats(entries)
        assertEquals(4, s.total)
        assertEquals(1, s.unread)
        assertEquals(2, s.reading)
        assertEquals(1, s.finished)
        assertEquals(1, s.favorites)
        assertEquals(2, s.percentKnown)
        // #216 复算新四舍五入口径：条目百分比 r 1/4=25、f 4/4=100（n 总量为 0 不计、u 无进度不计），percentKnown=2；avg=(25+100+1)/2=63（旧向下截断平均 (25+100)/2=62 已废止）
        assertEquals(63, s.avgPercent)
    }

    @Test fun filterFavoritesAndStates() {
        val entries = listOf(
            MediaEntry(item("fav", "Fav", 1, favorite = true), prog("fav", 1, 10)),
            MediaEntry(item("plain", "Plain", 1), prog("plain", 1, 10))
        )
        assertEquals(listOf("v:fav"), MediaLibraryQuery.filterByState(entries, MediaStateFilter.FAVORITES).map { it.item.key })
        assertEquals(2, MediaLibraryQuery.filterByState(entries, MediaStateFilter.READING).size)
        assertEquals(entries, MediaLibraryQuery.filterByState(entries, MediaStateFilter.ALL))
    }
}
