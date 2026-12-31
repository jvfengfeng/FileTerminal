package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第339批 回收站与最近记录界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch339TrashRecentTest {

    @Test fun parentPathMiddleEllipsis() {
        // 44 字内原样；超限中段省略共 44 保根段与近端目录；空回空串；单段原样；反斜杠经父目录口径归一
        assertEquals("/storage/emulated/0/DCIM", TrashRules.displayParentPath339("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals("photo.jpg", TrashRules.displayParentPath339("photo.jpg"))
        assertEquals("", TrashRules.displayParentPath339(null))
        assertEquals("", TrashRules.displayParentPath339(""))
        val longPath = "/storage/emulated/0/Android/data/com.example/files/Download/photo.jpg"
        val shown = TrashRules.displayParentPath339(longPath)
        assertEquals(44, shown.length)
        assertTrue(shown.startsWith("/storage/emulated/0/"))
        assertTrue(shown.endsWith("/Download"))
        assertTrue(shown.contains("…"))
        val win = TrashRules.displayParentPath339("C:\\dir\\file.txt")
        assertEquals("C:/dir", win)
    }

    @Test fun confirmNameKeepsExtension() {
        // 彻底删除确认长名与第337批同口径：超 28 字省略号开头保留尾段加短扩展名共 28；短名原样（本地与保险箱两处共用）
        val withExt = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, withExt.length)
        val shown = DialogText.confirmNameText337(withExt)
        assertEquals("…".plus("nopqrstuvwxyz0123456789").plus(".jpg"), shown)
        assertEquals(28, shown.length)
        assertEquals("a.txt", DialogText.confirmNameText337("a.txt"))
        // 清空观看记录确认文案：条数直拼、负值钳 0、进度一并清空后果一次说清
        assertEquals("确定清空全部 3 条观看记录吗？每条的播放进度会一并清空回到未开始，分组和视频文件本身不受影响。", RecentWatched.clearConfirmText339(3))
        assertEquals("确定清空全部 0 条观看记录吗？每条的播放进度会一并清空回到未开始，分组和视频文件本身不受影响。", RecentWatched.clearConfirmText339(-1))
    }

    @Test fun baseLineRegression() {
        // 回归：父目录去尾段、删除状态拼接、视频最近观看行口径与卡片进度去重不变
        assertEquals("/storage/emulated/0/DCIM", TrashRules.displayParentPath("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals("待清理", TrashRules.deletedStatusText("", false, 0L, 1000L))
        val watched = RecentWatchedEntry(key = "f:/v.mp4", title = "v.mp4", valueMs = 950L, totalMs = 1000L, updatedAt = 1000L)
        assertEquals(95, watched.percent)
        assertEquals("已看完", RecentWatched.lineOf(watched))
        assertEquals("读到第 3 章", CardInfoDedup.finishedProgressSummary("读到第 3 章", false))
        assertEquals(null, CardInfoDedup.visibleProgressSummary("读到第 3 章", true))
    }
}