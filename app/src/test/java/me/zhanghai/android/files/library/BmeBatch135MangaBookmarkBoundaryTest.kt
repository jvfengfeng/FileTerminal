package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.MangaNextChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第135批：漫画书签/章节进度/下一话边界纯逻辑单测（自然排序决胜、书签当前总页钳制、跨话进度不串话、最后一话口径；断言手工复算）。 */
class BmeBatch135MangaBookmarkBoundaryTest {

    private fun bm(page: Int, total: Int, at: Long = 0L) = MangaBookmark(page, total, at)

    private fun e(key: String, name: String, dir: Boolean = false, trashed: Boolean = false, imgFolder: Boolean = false) =
        MangaNextChapter.Entry(key, name, dir, trashed, imgFolder)

    @Test fun naturalOrderTieBreakDeterministic() {
        // 第2话 vs 第02话：数值段相等(2==02)，全段相等后以原始长度决胜：短串(第2话)先、长串(第02话)后；与输入顺序无关
        val a = listOf("\u7b2c02\u8bdd.cbz", "\u7b2c2\u8bdd.cbz", "\u7b2c10\u8bdd.cbz")
        val sorted = a.sortedWith(me.zhanghai.android.files.reader.NaturalOrder)
        assertEquals(listOf("\u7b2c2\u8bdd.cbz", "\u7b2c02\u8bdd.cbz", "\u7b2c10\u8bdd.cbz"), sorted)
        assertEquals(sorted, a.reversed().sortedWith(me.zhanghai.android.files.reader.NaturalOrder))
        // 同长仅大小写不同：大写在前（原始字典序 'A'=65 < 'a'=97）
        assertTrue(me.zhanghai.android.files.reader.NaturalOrder.compare("CH2.cbz", "ch2.cbz") < 0)
        // 10话与2话：数值长度优先，2 在 10 前（既有口径回归）
        assertTrue(me.zhanghai.android.files.reader.NaturalOrder.compare("\u7b2c2\u8bdd", "\u7b2c10\u8bdd") < 0)
        // 番外与正篇：首字符字典序 U+756A(番) < U+7B2C(第)，番外排在第N话之前——纯自然序口径不做番外特判（核查结论）
        val mixed = listOf("\u756a\u5916.cbz", "\u7b2c2\u8bdd.cbz", "\u7b2c1\u8bdd.cbz")
        assertEquals(listOf("\u756a\u5916.cbz", "\u7b2c1\u8bdd.cbz", "\u7b2c2\u8bdd.cbz"), mixed.sortedWith(me.zhanghai.android.files.reader.NaturalOrder))
    }

    @Test fun nextChapterWithLeadingZeroAndLast() {
        val entries = listOf(
            e("f:/m/\u7b2c02\u8bdd.cbz", "\u7b2c02\u8bdd.cbz"),
            e("f:/m/\u7b2c2\u8bdd.cbz", "\u7b2c2\u8bdd.cbz"),
            e("f:/m/\u7b2c10\u8bdd.cbz", "\u7b2c10\u8bdd.cbz"),
            e("v:trashed", "\u7b2c3\u8bdd.cbz", trashed = true)
        )
        // 排序（第2话短串在前、第02话次之、10在后、回收站排除）：[第2话, 第02话, 第10话]
        assertEquals(listOf("\u7b2c2\u8bdd.cbz", "\u7b2c02\u8bdd.cbz", "\u7b2c10\u8bdd.cbz"), MangaNextChapter.sortedManga(entries).map { it.name })
        assertEquals("\u7b2c02\u8bdd.cbz", MangaNextChapter.nextOf(entries, "f:/m/\u7b2c2\u8bdd.cbz").next?.name)
        // 最后一话：Reason.LAST、next=null，UI 仅「知道了」按钮（既有对话框口径，prompt/openLabel 稳定）
        val last = MangaNextChapter.nextOf(entries, "f:/m/\u7b2c10\u8bdd.cbz")
        assertEquals(MangaNextChapter.Reason.LAST, last.reason)
        assertEquals(null, last.next)
        assertEquals("\u5df2\u662f\u6700\u540e\u4e00\u8bdd", MangaNextChapter.promptFor(last))
        // 当前项不在候选（已删/回收站/单图）-> UNKNOWN_CURRENT，不误找下一话
        assertEquals(MangaNextChapter.Reason.UNKNOWN_CURRENT, MangaNextChapter.nextOf(entries, "f:/m/\u7b2c99\u8bdd.cbz").reason)
        assertEquals(MangaNextChapter.Reason.UNKNOWN_CURRENT, MangaNextChapter.nextOf(entries, "v:trashed").reason)
    }

    @Test fun bookmarkClampUsesCurrentTotal() {
        // 文件替换：旧书签页19/共20，新文件共10页。containsPage：旧 clamp(19,20)=19 != 钳后查询页9，且 19>=10 不亮末页
        val old = listOf(bm(19, 20, 100L), bm(5, 20, 200L))
        assertFalse(MangaHighlightPages.containsPage(old, 9, 10))
        assertTrue(MangaHighlightPages.containsPage(old, 5, 10))
        // 当前总页未知(0)：查询页钳为 0，仅页0 书签命中（Batch71 clampPage(total<=0)=0 口径）；含页0 时命中
        val withZero = listOf(bm(0, 20, 50L), bm(5, 20, 200L))
        assertTrue(MangaHighlightPages.containsPage(withZero, 19, 0))
        assertFalse(MangaHighlightPages.containsPage(old, 19, 0))
        // restorePage：当前总页优先钳 9；未知时按自有总页钳 19；自有总页缺失时归 0
        assertEquals(9, MangaHighlightPages.restorePage(bm(19, 20), 10))
        assertEquals(5, MangaHighlightPages.restorePage(bm(5, 20), 10))
        assertEquals(19, MangaHighlightPages.restorePage(bm(19, 20), 0))
        assertEquals(19, MangaHighlightPages.restorePage(bm(99, 20), 0))
        assertEquals(0, MangaHighlightPages.restorePage(bm(7, 0), 0))
        // displayTotal：当前已知优先；未知回退自有总页（负值归 0）
        assertEquals(10, MangaHighlightPages.displayTotal(bm(5, 20), 10))
        assertEquals(20, MangaHighlightPages.displayTotal(bm(5, 20), 0))
        assertEquals(0, MangaHighlightPages.displayTotal(bm(5, -3), 0))
        // removePage 对称：当前总页 10 时删页9 不误删旧页19 书签（旧书签超出当前总页）
        val after = MangaHighlightPages.removePage(old, 9, 10)
        assertEquals(listOf(19, 5), after.map { it.pageIndex })
        // 当前总页未知(0)时查询页钳为 0：删「页0」不删页19/页5；删页5(当前总页10) -> 仅剩旧页19
        assertEquals(listOf(19, 5), MangaHighlightPages.removePage(old, 0, 0).map { it.pageIndex })
        assertEquals(listOf(19), MangaHighlightPages.removePage(old, 5, 10).map { it.pageIndex })
    }

    @Test fun addDedupByClampedPageRegression() {
        // 既有口径：同页重复加保留首条；越界页按自有总页钳后判重（页99/共10 与页9 同页）
        var list = MangaHighlightPages.add(emptyList(), bm(9, 10, 300L))
        list = MangaHighlightPages.add(list, bm(99, 10, 400L))
        assertEquals(listOf(9), list.map { it.pageIndex })
        assertEquals(300L, list.first().createdAt)
        // 不同总页同钳页判重：页9/共20 先存，再加页99/共10（钳 9）仍判重保留首条
        var list2 = MangaHighlightPages.add(emptyList(), bm(9, 20, 100L))
        list2 = MangaHighlightPages.add(list2, bm(99, 10, 200L))
        assertEquals(1, list2.size)
        assertEquals(20, list2.first().totalPages)
        // 跨话不串话（纯逻辑层 list 隔离）：两话各自书签 list 独立，页码互不影响
        val ch1 = MangaHighlightPages.add(emptyList(), bm(5, 20, 1L))
        val ch2 = MangaHighlightPages.add(emptyList(), bm(5, 30, 2L))
        assertEquals(20, ch1.first().totalPages)
        assertEquals(30, ch2.first().totalPages)
    }
}
