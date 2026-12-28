package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch71Test {

    private fun bm(page: Int, total: Int, at: Long) = MangaBookmark(page, total, at)

    private fun watched(key: String, valueMs: Long, totalMs: Long, at: Long) =
        RecentWatchedEntry(key, key, valueMs, totalMs, at)

    @Test fun highlightDedupAndSort() {
        // 手工核算：先加页5(at300)，再加页2(at100) -> 按页码升序 [2,5]；同页5(at400)重复加 -> 仍 [2,5] 且原条目保留(at300)
        var list = MangaHighlightPages.add(emptyList(), bm(5, 20, 300L))
        list = MangaHighlightPages.add(list, bm(2, 20, 100L))
        assertEquals(listOf(2, 5), list.map { it.pageIndex })
        val before = list
        list = MangaHighlightPages.add(list, bm(5, 20, 400L))
        assertEquals(before, list)
        assertEquals(300L, list.first { it.pageIndex == 5 }.createdAt)
        // 移除中间页：[2,5,9] 移除页5 -> [2,9]
        var list2 = MangaHighlightPages.add(list, bm(9, 20, 200L))
        assertEquals(listOf(2, 5, 9), list2.map { it.pageIndex })
        list2 = MangaHighlightPages.removePage(list2, 5, 20)
        assertEquals(listOf(2, 9), list2.map { it.pageIndex })
    }

    @Test fun highlightClampAndScopeKeys() {
        // 手工核算钳制：total=10 时页码上限 9；99 -> 9；-3 -> 0；total=0 -> 0
        assertEquals(9, MangaHighlightPages.clampPage(99, 10))
        assertEquals(0, MangaHighlightPages.clampPage(-3, 10))
        assertEquals(0, MangaHighlightPages.clampPage(5, 0))
        assertEquals(0, MangaHighlightPages.clampPage(0, 10))
        // normalize：页99/总10 -> 页9；总页不改（仍10）
        val n = MangaHighlightPages.normalize(bm(99, 10, 7L))
        assertEquals(9, n.pageIndex)
        assertEquals(10, n.totalPages)
        // 负总页钳到 0 且页码归 0
        val n2 = MangaHighlightPages.normalize(bm(3, -1, 7L))
        assertEquals(0, n2.pageIndex)
        assertEquals(0, n2.totalPages)

        // 作用域隔离口径：本地 key f: 与保险箱 key v: 的收藏按 key 分表（MediaLibrary 层口径，
        // 纯逻辑层以 list 为单位）——这里验 containsPage 以钳制后页码判定，越界页与已有页视为同页
        val one = MangaHighlightPages.add(emptyList(), bm(9, 10, 1L))
        assertTrue(MangaHighlightPages.containsPage(one, 99, 10))
        assertTrue(MangaHighlightPages.containsPage(one, 9, 10))
        assertFalse(MangaHighlightPages.containsPage(one, 8, 10))
        // keyScope 作用域划分（MediaTypes 口径）：f: -> local，v: -> vault
        assertEquals(MediaLibrary.SCOPE_LOCAL, MediaLibrary.keyScope("f:/a.cbz"))
        assertEquals(MediaLibrary.SCOPE_VAULT, MediaLibrary.keyScope("v:n1"))
    }

    @Test fun watchedPercentClampAndWatchedMark() {
        // 手工核算（#216 与第120批统一四舍五入：percent=(value*100+total/2)/total，钳 0..100；已看完阈值 >=95）：
        // 950/1000 -> 95 已看完；949/1000 -> (94900+500)/1000=95 已看完（旧截断 94 未完口径已废止）；1000/1000 -> 100 已看完；0/1000 -> 0
        // total<=0 -> percent 0 且未看完；负 value -> 0；超额 value 1500/1000 -> 100 已看完
        assertEquals(95, RecentWatched.percentOf(950L, 1000L))
        assertTrue(RecentWatched.isWatched(950L, 1000L))
        assertEquals(95, RecentWatched.percentOf(949L, 1000L))
        assertTrue(RecentWatched.isWatched(949L, 1000L))
        assertEquals(100, RecentWatched.percentOf(1000L, 1000L))
        assertTrue(RecentWatched.isWatched(1000L, 1000L))
        assertEquals(0, RecentWatched.percentOf(0L, 1000L))
        assertEquals(0, RecentWatched.percentOf(500L, 0L))
        assertFalse(RecentWatched.isWatched(500L, 0L))
        assertEquals(0, RecentWatched.percentOf(-10L, 1000L))
        assertEquals(100, RecentWatched.percentOf(1500L, 1000L))
        assertTrue(RecentWatched.isWatched(1500L, 1000L))
        // lineOf：已看完标「已看完」，未完显示「进度 X%」
        assertEquals("已看完", RecentWatched.lineOf(watched("f:/a.mp4", 950L, 1000L, 1L)))
        assertEquals("进度 50%", RecentWatched.lineOf(watched("f:/a.mp4", 500L, 1000L, 1L)))
    }

    @Test fun watchedDedupUpdateAndSort() {
        // 手工核算：先记 a(at100)，再记 b(at200) -> 时间倒序 [b, a]；同 key a 再记(at300,99%) -> 去重更新为 [a(300), b(200)] 仅 2 条
        var list = RecentWatched.record(emptyList(), watched("f:/a.mp4", 100L, 1000L, 100L))
        list = RecentWatched.record(list, watched("f:/b.mp4", 200L, 1000L, 200L))
        assertEquals(listOf("f:/b.mp4", "f:/a.mp4"), list.map { it.key })
        list = RecentWatched.record(list, watched("f:/a.mp4", 990L, 1000L, 300L))
        assertEquals(2, list.size)
        assertEquals(listOf("f:/a.mp4", "f:/b.mp4"), list.map { it.key })
        assertEquals(99, list.first().percent)
        assertTrue(list.first().watched)
        // 单条移除：移除 a -> 只剩 b
        val removed = RecentWatched.remove(list, "f:/a.mp4")
        assertEquals(listOf("f:/b.mp4"), removed.map { it.key })
        // 移除不存在 key 原样
        assertEquals(list, RecentWatched.remove(list, "f:/nope.mp4"))
    }

    @Test fun watchedScopeAndCap() {
        // 作用域隔离：本地 f: 与保险箱 v: 互不串域
        val mixed = listOf(
            watched("f:/loc.mp4", 100L, 1000L, 500L),
            watched("v:n1", 100L, 1000L, 400L),
            watched("f:/loc2.mp4", 100L, 1000L, 600L)
        )
        val local = RecentWatched.forScope(mixed, MediaLibrary.SCOPE_LOCAL)
        assertEquals(listOf("f:/loc.mp4", "f:/loc2.mp4"), local.map { it.key })
        val vault = RecentWatched.forScope(mixed, MediaLibrary.SCOPE_VAULT)
        assertEquals(listOf("v:n1"), vault.map { it.key })

        // 上限裁剪：连续记录 35 条(at 1..35)，只保留最近 30 条(at 35..6)
        var capped: List<RecentWatchedEntry> = emptyList()
        for (i in 1..35) {
            capped = RecentWatched.record(capped, watched("f:/v" + i + ".mp4", 100L, 1000L, i.toLong()))
        }
        assertEquals(30, capped.size)
        assertEquals("f:/v35.mp4", capped.first().key)
        assertEquals("f:/v6.mp4", capped.last().key)
        // sorted 同样裁剪到 30
        val many = (1..35).map { watched("f:/v" + it + ".mp4", 100L, 1000L, it.toLong()) }
        assertEquals(30, RecentWatched.sorted(many).size)
    }

    @Test fun watchedEmptyAndNegatives() {
        // 空列表：record/remove/sorted/forScope 均安全
        assertTrue(RecentWatched.sorted(emptyList()).isEmpty())
        assertTrue(RecentWatched.remove(emptyList(), "f:/a.mp4").isEmpty())
        assertTrue(RecentWatched.forScope(emptyList(), MediaLibrary.SCOPE_LOCAL).isEmpty())
        // 负值钳制：normalize 后 value/total 非负
        val n = RecentWatched.normalize(watched("f:/a.mp4", -5L, -100L, 1L))
        assertEquals(0L, n.valueMs)
        assertEquals(0L, n.totalMs)
        assertEquals(0, n.percent)
        assertFalse(n.watched)
    }
}
