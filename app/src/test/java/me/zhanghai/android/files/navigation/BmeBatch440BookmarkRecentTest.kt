package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.library.RecentWatched
import me.zhanghai.android.files.library.RecentWatchedEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第440批 书签与最近文件列表 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch440BookmarkRecentTest {

    @Test fun bookmarkRowPathHidesInvalidSubtitle() {
        // 有效：沿用第248批去尾段（Camera 与尾段同名只显父目录）
        assertEquals("/storage/emulated/0/DCIM", BookmarkEntryRules.bookmarkRowPath440("/storage/emulated/0/DCIM/Camera", "Camera", true))
        // 失效：副行隐藏回空串（名行已显已失效后缀）
        assertEquals("", BookmarkEntryRules.bookmarkRowPath440("/storage/emulated/0/DCIM/Camera", "Camera", false))
        // 存在性未知沿用有效口径
        assertEquals("/storage/emulated/0/DCIM", BookmarkEntryRules.bookmarkRowPath440("/storage/emulated/0/DCIM/Camera", "Camera", null))
        // 自定义异名保留全路径
        assertEquals("/a/DCIM", BookmarkEntryRules.bookmarkRowPath440("/a/DCIM", "照片", true))
    }

    @Test fun resumeLabelMatchesWatchedState() {
        fun e(v: Long, t: Long) = RecentWatchedEntry("f:/x", "t", v, t, 1L)
        // 总量未知未看完续播
        assertEquals("续播", RecentWatched.resumeActionLabel440(e(0L, 0L)))
        // 中途续播
        assertEquals("续播", RecentWatched.resumeActionLabel440(e(500L, 1000L)))
        // 四舍五入 949/1000 为 95 已看完回重新播放（第120批百分口径回归）
        assertEquals(95, RecentWatched.percentOf(949L, 1000L))
        assertEquals("重新播放", RecentWatched.resumeActionLabel440(e(949L, 1000L)))
        // 满进度重新播放
        assertEquals("重新播放", RecentWatched.resumeActionLabel440(e(1000L, 1000L)))
        // 负进度钳零续播
        assertEquals("续播", RecentWatched.resumeActionLabel440(e(-1L, 1000L)))
        // 副行口径不变：已看完只报已看完不报百分比
        assertEquals("已看完", RecentWatched.lineOf(e(1000L, 1000L)))
        assertEquals("进度 50%", RecentWatched.lineOf(e(500L, 1000L)))
    }

    @Test fun recentTitleTruncated28() {
        assertEquals("", RecentWatched.recentTitle440(null))
        assertEquals("", RecentWatched.recentTitle440("  "))
        assertEquals("a".repeat(28), RecentWatched.recentTitle440("a".repeat(28)))
        val capped = RecentWatched.recentTitle440("a".repeat(30))
        assertEquals("a".repeat(27) + "…", capped)
        assertEquals(28, capped.length)
        assertTrue(capped.endsWith("…"))
    }

    @Test fun bookmarkRegressions343And342() {
        // 第343批回归：失效名后缀保全总长28不变
        assertEquals("我的照片（已失效）", BookmarkEntryRules.listBookmarkName343("我的照片", false))
        assertEquals(24, BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), false).length)
        assertTrue(BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), false).endsWith("（已失效）"))
    }
}
