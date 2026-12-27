package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch73Test {

    private fun note(ch: Int, para: Int, at: Long, excerpt: String, ann: String = "") =
        NovelBookmark(chapterIndex = ch, paragraphIndex = para, createdAt = at, excerpt = excerpt, note = ann)

    @Test fun tagsNormalizeDedupAndCaps() {
        // 手工核算：trim+小写、空白丢弃、去重保序（Foo/foo 同一）、单标签截 24 字、最多 8 个
        assertEquals(listOf("foo", "bar"), VaultTags.normalizeAll(listOf(" Foo ", "foo", "", "  ", "BAR", "bar")))
        assertEquals("", VaultTags.normalizeOne("   "))
        assertEquals("abcdefghijklmnopqrstuvwx", VaultTags.normalizeOne("abcdefghijklmnopqrstuvwxYZ")) // 24 字截断（前 24）
        val many = VaultTags.normalizeAll((1..10).map { "t" + it })
        assertEquals(8, many.size)
        assertEquals("t1", many.first()); assertEquals("t8", many.last())
        // parseInput：空格/逗号/中文逗号/顿号分隔，空串返回空列表
        assertEquals(listOf("a", "b", "c", "d"), VaultTags.parseInput("a b，c、d"))
        assertEquals(emptyList<String>(), VaultTags.parseInput(""))
        assertEquals(emptyList<String>(), VaultTags.parseInput(null))
    }

    @Test fun tagsBatchAddRemoveAndNote() {
        // 手工核算 applyEdit：先移除再添加
        // existing [a,b,c]，remove [b] -> [a,c]，add [d,a] -> 并集保序 [a,c,d]
        assertEquals(listOf("a", "c", "d"), VaultTags.applyEdit(listOf("a", "b", "c"), listOf("d", "a"), listOf("b")))
        // 同标签既移除又添加 -> 添加胜出：existing [x,y] remove [x] add [x,z] -> [y,x,z]
        assertEquals(listOf("y", "x", "z"), VaultTags.applyEdit(listOf("x", "y"), listOf("x", "z"), listOf("x")))
        // 达上限：existing 满 8，add 新标签被截断不入（保序在前 8）
        val full = (1..8).map { "n" + it }
        assertEquals(full, VaultTags.added(full, listOf("extra")))
        // remove 不存在的标签原样；空 add/remove 原样
        assertEquals(listOf("a"), VaultTags.removed(listOf("a"), listOf("zzz")))
        assertEquals(listOf("a"), VaultTags.applyEdit(listOf("a"), emptyList(), emptyList()))
        // 备注：trim + 200 字截断（手工：201 字 -> 200 字，首尾空白先 trim）
        assertEquals("你好", VaultTags.normalizeNote("  你好  "))
        assertEquals(200, VaultTags.normalizeNote("备".repeat(201)).length)
        assertEquals("", VaultTags.normalizeNote(null))
        // 搜索命中：包含匹配、不区分大小写；空关键词恒 false
        assertTrue(VaultTags.matchesKeyword(listOf("Photo", "Trip"), "hot"))
        assertTrue(VaultTags.matchesKeyword(listOf("photo"), "HOT"))
        assertFalse(VaultTags.matchesKeyword(listOf("photo"), ""))
        assertFalse(VaultTags.matchesKeyword(emptyList(), "x"))
    }

    @Test fun highlightFilterKeywordAndTime() {
        // 手工核算筛选（AND 语义，时间含端点）
        val n1 = note(0, 0, 1000L, "春夜月色清", "喜欢")
        val n2 = note(0, 1, 2000L, "秋日黄昏", "")
        val n3 = note(1, 0, 3000L, "冬雪", "春夜伏笔")
        val all = listOf(n1, n2, n3)
        // 无筛选（默认 Filter）-> 全保留
        assertEquals(all, NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter()))
        // 关键词「春夜」命中 n1 摘录与 n3 批注 -> [n1,n3]
        assertEquals(listOf(n1, n3), NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter(keyword = "春夜")))
        // 关键词大小写不敏感 + 空白规范化："  春夜  " -> 春夜 同上
        assertEquals(listOf(n1, n3), NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter(keyword = "  春夜  ")))
        // 时间 [2000,3000] 含端点 -> [n2,n3]
        assertEquals(listOf(n2, n3), NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter(fromMs = 2000L, toMs = 3000L)))
        // 关键词+时间 AND：「春夜」且 >=2500 -> 仅 n3(3000)
        assertEquals(listOf(n3), NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter(keyword = "春夜", fromMs = 2500L)))
        // 无命中 -> 空列表
        assertEquals(emptyList<NovelBookmark>(), NovelHighlightNotes.filtered(all, NovelHighlightNotes.Filter(keyword = "不存在")))
        // createdAt=0：无时间筛选保留、设时间界剔除
        val n0 = note(2, 0, 0L, "春夜无时间", "")
        assertTrue(NovelHighlightNotes.matchesFilter(n0, NovelHighlightNotes.Filter(keyword = "春夜")))
        assertFalse(NovelHighlightNotes.matchesFilter(n0, NovelHighlightNotes.Filter(keyword = "春夜", fromMs = 1L)))
        assertEquals("", NovelHighlightNotes.normalizeKeyword("   "))
        // filterSummary：无筛选空串；有筛选含命中/总数
        assertEquals("", NovelHighlightNotes.filterSummary(3, 3, NovelHighlightNotes.Filter()))
        assertTrue(NovelHighlightNotes.filterSummary(3, 1, NovelHighlightNotes.Filter(keyword = "春夜")).contains("命中 1/3"))
    }

    @Test fun highlightExportFilteredFormatAndVaultRedaction() {
        val n1 = note(0, 0, 1000L, "春夜月色清", "喜欢")
        val n2 = note(0, 1, 2000L, "秋日黄昏", "")
        val local = NovelHighlightNotes.exportFiltered("f:/book.txt", "测试书", listOf(n1, n2), { idx -> "第" + (idx + 1) + "章-" + idx.toString() }, NovelHighlightNotes.Filter(keyword = "春夜"))
        // 手工核算本地筛选导出：头行含共 1 项、筛选摘要命中 1/2、逐项行含摘录与批注与时间
        assertTrue(local.contains("笔记清单：测试书（共 1 项）"))
        assertTrue(local.contains("命中 1/2"))
        assertTrue(local.contains("春夜月色清"))
        assertTrue(local.contains("批注：喜欢"))
        assertFalse(local.contains("秋日黄昏"))
        // 空结果本地：头 + 无符合筛选条件的笔记。
        val emptyLocal = NovelHighlightNotes.exportFiltered("f:/book.txt", "测试书", listOf(n1), { null }, NovelHighlightNotes.Filter(keyword = "不存在"))
        assertTrue(emptyLocal.contains("无符合筛选条件的笔记。"))
        assertTrue(emptyLocal.contains("共 0 项"))
        // 无筛选时 exportFiltered 与既有 exportText 逐字一致
        assertEquals(
            NovelHighlightNotes.exportText("f:/book.txt", "测试书", listOf(n1, n2)) { null },
            NovelHighlightNotes.exportFiltered("f:/book.txt", "测试书", listOf(n1, n2), { null }, NovelHighlightNotes.Filter())
        )
        // 保险箱：筛选后仍只含统计头+位置占位，绝不含摘录/批注/书名/路径明文
        val vaultText = NovelHighlightNotes.exportFiltered("v:n1", "绝密书名", listOf(n1, n2), { "密章" }, NovelHighlightNotes.Filter(keyword = "春夜"))
        assertTrue(vaultText.contains("保险箱笔记清单（共 1 项）"))
        assertFalse(vaultText.contains("春夜月色清"))
        assertFalse(vaultText.contains("喜欢"))
        assertFalse(vaultText.contains("绝密书名"))
        assertFalse(vaultText.contains("密章"))
        assertFalse(vaultText.contains("f:/"))
        // 保险箱空筛选结果：统计头 + 暂无笔记。
        val vaultEmpty = NovelHighlightNotes.exportFiltered("v:n1", "x", listOf(n1), { null }, NovelHighlightNotes.Filter(keyword = "不存在"))
        assertTrue(vaultEmpty.contains("共 0 项"))
        assertTrue(vaultEmpty.contains("暂无笔记。"))
    }
}
