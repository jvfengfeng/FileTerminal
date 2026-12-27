package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.MangaNextChapter
import me.zhanghai.android.files.vault.VaultPin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch66Test {

    private fun e(key: String, name: String, dir: Boolean = false, trashed: Boolean = false, imgFolder: Boolean = false) =
        MangaNextChapter.Entry(key, name, dir, trashed, imgFolder)

    private val siblings = listOf(
        e("f:/m/ch10.cbz", "ch10.cbz"),
        e("f:/m/ch2.cbz", "ch2.cbz"),
        e("f:/m/ch1.cbz", "ch1.cbz"),
        e("f:/m/readme.txt", "readme.txt"),
        e("f:/m/cover.jpg", "cover.jpg"),
        e("f:/m/ch3", "ch3", dir = true, imgFolder = true),
        e("f:/m/notes", "notes", dir = true, imgFolder = false),
        e("f:/m/ch4.cbz", "ch4.cbz", trashed = true)
    )

    @Test fun nextNaturalOrderSkipsNonMangaAndTrash() {
        val sorted = MangaNextChapter.sortedManga(siblings).map { it.name }
        assertEquals(listOf("ch1.cbz", "ch2.cbz", "ch3", "ch10.cbz"), sorted)
        val d1 = MangaNextChapter.nextOf(siblings, "f:/m/ch1.cbz")
        assertEquals(MangaNextChapter.Reason.FOUND, d1.reason)
        assertEquals("ch2.cbz", d1.next?.name)
        val d2 = MangaNextChapter.nextOf(siblings, "f:/m/ch2.cbz")
        assertEquals("ch3", d2.next?.name)
        val d3 = MangaNextChapter.nextOf(siblings, "f:/m/ch3")
        assertEquals("ch10.cbz", d3.next?.name)
    }

    @Test fun nextLastAndUnknown() {
        val last = MangaNextChapter.nextOf(siblings, "f:/m/ch10.cbz")
        assertEquals(MangaNextChapter.Reason.LAST, last.reason)
        assertEquals(null, last.next)
        assertEquals("已是最后一话", MangaNextChapter.promptFor(last))
        assertEquals("已是最后一话", MangaNextChapter.openLabel(last))
        val unknown = MangaNextChapter.nextOf(siblings, "f:/m/readme.txt")
        assertEquals(MangaNextChapter.Reason.UNKNOWN_CURRENT, unknown.reason)
        val trashedCur = MangaNextChapter.nextOf(siblings, "f:/m/ch4.cbz")
        assertEquals(MangaNextChapter.Reason.UNKNOWN_CURRENT, trashedCur.reason)
        val ci = MangaNextChapter.nextOf(siblings, " F:/M/CH1.CBZ ")
        assertEquals(MangaNextChapter.Reason.FOUND, ci.reason)
    }

    @Test fun lastPageAndStripBottom() {
        assertTrue(MangaNextChapter.isAtLastPage(9, 10))
        assertFalse(MangaNextChapter.isAtLastPage(8, 10))
        assertFalse(MangaNextChapter.isAtLastPage(0, 0))
        assertTrue(MangaNextChapter.isStripAtBottom(4, 5))
        assertFalse(MangaNextChapter.isStripAtBottom(3, 5))
        assertEquals("打开下一话", MangaNextChapter.openLabel(MangaNextChapter.Decision(MangaNextChapter.Reason.FOUND, e("k", "ch2.cbz"))))
        assertEquals("下一话：ch2.cbz", MangaNextChapter.promptFor(MangaNextChapter.Decision(MangaNextChapter.Reason.FOUND, e("k", "ch2.cbz"))))
    }

    @Test fun pinComparePinnedFirstByTimeThenName() {
        // 置顶在文件组之前，多个置顶按时间倒序
        assertTrue(VaultPin.compareNodes(100L, false, "z.bin", 0L, true, "a-dir") < 0)
        assertTrue(VaultPin.compareNodes(200L, false, "b.bin", 100L, false, "a.bin") < 0)
        assertTrue(VaultPin.compareNodes(100L, false, "a.bin", 100L, false, "b.bin") < 0)
        // 非置顶保持文件夹优先、名称升序（既有口径）
        assertTrue(VaultPin.compareNodes(0L, true, "z-dir", 0L, false, "a.bin") < 0)
        assertTrue(VaultPin.compareNodes(0L, false, "a.bin", 0L, false, "b.bin") < 0)
        assertEquals(0L, VaultPin.clampedPinnedAt(-5L))
        assertEquals(123L, VaultPin.clampedPinnedAt(123L))
        assertTrue(VaultPin.isPinned(1L))
        assertFalse(VaultPin.isPinned(0L))
        assertEquals(0L, VaultPin.toggleStamp(100L, 999L))
        assertEquals(999L, VaultPin.toggleStamp(0L, 999L))
    }
}
