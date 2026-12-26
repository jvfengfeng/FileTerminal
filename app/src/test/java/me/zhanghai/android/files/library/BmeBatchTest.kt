package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import me.zhanghai.android.files.vault.VaultAutoLock
import me.zhanghai.android.files.ui.player.PlaybackSpeed

class BmeBatchTest {

    // ---- 任务1 漫画书签纯逻辑 ----
    @Test fun mangaBookmarksDedupeByPageAndSort() {
        var list = MangaBookmarks.add(emptyList(), MangaBookmark(5, 20, 300))
        list = MangaBookmarks.add(list, MangaBookmark(2, 20, 100))
        list = MangaBookmarks.add(list, MangaBookmark(5, 99, 400)) // 同页去重
        assertEquals(2, list.size)
        assertEquals(listOf(2, 5), list.map { it.pageIndex })
        assertEquals(20, list[1].totalPages) // 首次值保留
        assertTrue(MangaBookmarks.contains(list, MangaBookmark(2, 0, 0)))
        list = MangaBookmarks.remove(list, MangaBookmark(2, 0, 0))
        assertEquals(listOf(5), list.map { it.pageIndex })
    }

    @Test fun mangaBookmarksNormalizeAndCap() {
        val n = MangaBookmarks.normalize(MangaBookmark(-3, -1, 0))
        assertEquals(0, n.pageIndex); assertEquals(0, n.totalPages)
        var list: List<MangaBookmark> = emptyList()
        for (i in 0 until 205) list = MangaBookmarks.add(list, MangaBookmark(i, 300, i.toLong()))
        assertEquals(MangaBookmarks.MAX_BOOKMARKS, list.size)
        assertEquals(5, list.first().pageIndex) // 超上限丢最旧（takeLast）
    }

    // ---- 任务2 自动上锁纯逻辑 ----
    @Test fun vaultAutoLockOptionsAndFallback() {
        assertEquals(60_000L, VaultAutoLock.delayMsFor(60))
        assertEquals(300_000L, VaultAutoLock.delayMsFor(300))
        assertEquals(900_000L, VaultAutoLock.delayMsFor(900))
        assertNull(VaultAutoLock.delayMsFor(0))
        assertFalse(VaultAutoLock.shouldAutoLock(0))
        assertTrue(VaultAutoLock.shouldAutoLock(60))
        // 非法值回退默认 60 秒（保持既有行为）
        assertEquals(60L, VaultAutoLock.normalize(12345))
        assertEquals(60L, VaultAutoLock.normalize(-5))
        assertEquals(60_000L, VaultAutoLock.delayMsFor(999))
    }

    // ---- 任务3 倍速恢复纯逻辑 ----
    @Test fun playbackSpeedRestoreClampsToGear() {
        assertEquals(1.0f, PlaybackSpeed.restore(1.0f))
        assertEquals(2.0f, PlaybackSpeed.restore(2.0f))
        assertEquals(0.5f, PlaybackSpeed.restore(0.1f))
        assertEquals(3.0f, PlaybackSpeed.restore(99f))
        assertEquals(1.0f, PlaybackSpeed.restore(Float.NaN))
        assertEquals(1.0f, PlaybackSpeed.restore(Float.POSITIVE_INFINITY))
        assertEquals(1.25f, PlaybackSpeed.restore(1.3f)) // 最近档位
        assertTrue(PlaybackSpeed.isValid(1.5f))
        assertFalse(PlaybackSpeed.isValid(1.4f))
        assertEquals(7, PlaybackSpeed.SPEEDS.size)
    }

    // ---- 任务4 统计总览纯函数 ----
    private fun entry(key: String, type: String, rating: Int = 0, spent: Long = 0, readOverride: Boolean? = null, progValue: Long = 0, progTotal: Long = 0) =
        MediaEntry(
            MediaItem(key = key, type = type, title = key, addedAt = 1, rating = rating, spentMs = spent, readOverride = readOverride),
            if (progTotal > 0) MediaProgress(key, type, key, progValue, null, 1, progTotal) else null
        )

    @Test fun overviewByTypeFinishedSpentRating() {
        val entries = listOf(
            entry("f:/v1", MediaLibrary.TYPE_VIDEO, rating = 5, spent = 60000, progValue = 100, progTotal = 100),
            entry("f:/v2", MediaLibrary.TYPE_VIDEO, rating = 3, spent = 30000, progValue = 50, progTotal = 100),
            entry("f:/n1", MediaLibrary.TYPE_NOVEL, spent = 120000, readOverride = true),
            entry("f:/m1", MediaLibrary.TYPE_MANGA, rating = 4, spent = 0),
            entry("f:/p1", MediaLibrary.TYPE_PDF, progValue = 2, progTotal = 10)
        )
        val o = MediaLibraryOverviewCalc.compute(entries)
        assertEquals(5, o.total)
        assertEquals(2, o.finished)
        assertEquals(210000L, o.spentMs)
        assertEquals(3, o.ratedCount)
        assertEquals(4.0, o.avgRating, 0.001)
        val video = o.byType.first { it.type == MediaLibrary.TYPE_VIDEO }
        assertEquals(2, video.total); assertEquals(1, video.finished); assertEquals(90000L, video.spentMs)
        assertEquals(4.0, video.avgRating, 0.001)
        val pdf = o.byType.first { it.type == MediaLibrary.TYPE_PDF }
        assertEquals(0, pdf.ratedCount); assertEquals(0.0, pdf.avgRating, 0.001)
        // 四类齐全（顺序 视频/小说/漫画/PDF）
        assertEquals(listOf("video", "novel", "manga", "pdf"), o.byType.map { it.type })
    }

    @Test fun overviewEmpty() {
        val o = MediaLibraryOverviewCalc.compute(emptyList())
        assertEquals(0, o.total); assertEquals(0, o.finished); assertEquals(0L, o.spentMs)
        assertEquals(0.0, o.avgRating, 0.001)
        assertEquals(4, o.byType.size)
        assertTrue(o.byType.all { it.total == 0 })
    }
}
