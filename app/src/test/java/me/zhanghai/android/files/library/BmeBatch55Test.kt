package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class BmeBatch55Test {

    private fun child(name: String, bytes: Long, isDir: Boolean = false, files: Int = 1, dirs: Int = 0, skipped: Int = 0) =
        FolderUsage.ChildStat(name, "/x/" + name, isDir, bytes, files, dirs, skipped)

    @Test fun folderEmptyAndSingleFile() {
        val empty = FolderUsage.aggregate(emptyList())
        assertEquals(0L, empty.bytes)
        assertEquals(0, empty.fileCount)
        assertEquals(0, empty.dirCount)
        assertEquals(0f, FolderUsage.ratio(0L, 0L))
        assertEquals(0f, FolderUsage.ratio(512L, 0L))
        assertEquals(0.5f, FolderUsage.ratio(512L, 1024L))
        assertEquals(1f, FolderUsage.ratio(2048L, 1024L))
        assertEquals(0f, FolderUsage.ratio(-1L, 1024L))
        assertEquals("0.0%", FolderUsage.percentText(0L, 0L))
        assertEquals("50.0%", FolderUsage.percentText(512L, 1024L))
        assertEquals("100.0%", FolderUsage.percentText(2048L, 1024L))
    }

    @Test fun folderAggregateAndRankDesc() {
        val children = listOf(
            child("small.txt", 1024L),
            child("big.bin", 5000L, files = 3),
            child("mid.dir", 2048L, isDir = true, files = 10, dirs = 2, skipped = 1),
            child("neg.dat", -5L, files = 0)
        )
        val totals = FolderUsage.aggregate(children)
        assertEquals(8072L, totals.bytes)
        assertEquals(14, totals.fileCount)
        assertEquals(2, totals.dirCount)
        assertEquals(1, totals.skippedDirs)
        val ranked = FolderUsage.rankChildren(children)
        assertEquals(listOf("big.bin", "mid.dir", "small.txt", "neg.dat"), ranked.map { it.name })
        assertEquals(8072L, totals.bytes)
    }

    @Test fun folderSummaryAndSizeFormatReuse() {
        assertEquals(CacheUsage.format(1024L), FolderUsage.sizeText(1024L))
        assertEquals("1.0 KB", FolderUsage.sizeText(1024L))
        assertEquals("0 B", FolderUsage.sizeText(-1L))
        assertEquals("共 1.0 KB，3 个文件，1 个文件夹", FolderUsage.summaryText(1024L, 3, 1, 0))
        assertEquals(
            "共 1.0 KB，3 个文件，1 个文件夹（跳过 2 个无权访问的子目录）",
            FolderUsage.summaryText(1024L, 3, 1, 2)
        )
        assertEquals("共 0 B，0 个文件，0 个文件夹", FolderUsage.summaryText(0L, 0, 0, 0))
    }

    @Test fun queueRemoveBeforeAfterCurrent() {
        val items = listOf("A", "B", "C", "D")
        val before = VideoQueue.removeAt(items, 2, 0)
        assertEquals(listOf("B", "C", "D"), before.items)
        assertEquals(1, before.currentIndex)
        assertEquals("A", before.removedItem)
        val after = VideoQueue.removeAt(items, 1, 3)
        assertEquals(listOf("A", "B", "C"), after.items)
        assertEquals(1, after.currentIndex)
        assertEquals("D", after.removedItem)
        val current = VideoQueue.removeAt(items, 1, 1)
        assertEquals(listOf("A", "C", "D"), current.items)
        assertEquals(1, current.currentIndex)
        assertEquals("B", current.removedItem)
        val lastCurrent = VideoQueue.removeAt(items, 3, 3)
        assertEquals(listOf("A", "B", "C"), lastCurrent.items)
        assertEquals(2, lastCurrent.currentIndex)
        assertEquals("D", lastCurrent.removedItem)
        val only = VideoQueue.removeAt(listOf("A"), 0, 0)
        assertEquals(emptyList<String>(), only.items)
        assertEquals(-1, only.currentIndex)
        val oob = VideoQueue.removeAt(items, 9, 99)
        assertEquals(items, oob.items)
        assertEquals(3, oob.currentIndex)
        assertEquals(null, oob.removedItem)
    }

    @Test fun queueMoveAcrossCurrentAndClamp() {
        val items = listOf("A", "B", "C", "D")
        val moveUp = VideoQueue.moveBy(items, 2, 1, -1)
        assertEquals(listOf("B", "A", "C", "D"), moveUp.items)
        assertEquals(2, moveUp.currentIndex)
        assertEquals(1, moveUp.movedFrom)
        assertEquals(0, moveUp.movedTo)
        val moveAcross = VideoQueue.moveBy(items, 1, 2, -1)
        assertEquals(listOf("A", "C", "B", "D"), moveAcross.items)
        assertEquals(2, moveAcross.currentIndex)
        val moveCurrent = VideoQueue.moveBy(items, 1, 1, 1)
        assertEquals(listOf("A", "C", "B", "D"), moveCurrent.items)
        assertEquals(2, moveCurrent.currentIndex)
        val atTop = VideoQueue.moveBy(items, 0, 0, -1)
        assertEquals(items, atTop.items)
        assertEquals(0, atTop.currentIndex)
        assertEquals(-1, atTop.movedFrom)
        val bigDelta = VideoQueue.moveBy(items, 0, 3, 99)
        assertEquals(items, bigDelta.items)
        val single = VideoQueue.moveBy(listOf("A"), 0, 0, 1)
        assertEquals(listOf("A"), single.items)
        assertEquals(0, single.currentIndex)
    }

    @Test fun queueClearKeepingCurrentAndTexts() {
        val items = listOf("A", "B", "C")
        val cleared = VideoQueue.clearKeepingCurrent(items, 1)
        assertEquals(listOf("B"), cleared.items)
        assertEquals(0, cleared.currentIndex)
        val clamped = VideoQueue.clearKeepingCurrent(items, 99)
        assertEquals(listOf("C"), clamped.items)
        assertEquals(0, clamped.currentIndex)
        val emptyCleared = VideoQueue.clearKeepingCurrent(emptyList<String>(), 0)
        assertEquals(emptyList<String>(), emptyCleared.items)
        assertEquals(-1, emptyCleared.currentIndex)
        assertEquals("队列（空）", VideoQueue.buttonText(0))
        assertEquals("队列（空）", VideoQueue.buttonText(-3))
        assertEquals("队列（单集）", VideoQueue.buttonText(1))
        assertEquals("队列（5）", VideoQueue.buttonText(5))
        assertFalse(VideoQueue.canManage(1))
        assertTrue(VideoQueue.canManage(2))
        assertEquals("队列为空，暂无可管理的视频。", VideoQueue.emptyText(0))
        assertEquals("当前队列只有正在播放的这一集，无法移除或调整顺序。", VideoQueue.emptyText(1))
    }
}
