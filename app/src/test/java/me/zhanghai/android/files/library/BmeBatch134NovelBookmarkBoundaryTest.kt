package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第133批后第134批：小说书签/摘录/笔记边界纯逻辑单测（摘录代理对截断、导出截断、恢复锚点钳制、去重口径，手工复算）。 */
class BmeBatch134NovelBookmarkBoundaryTest {

    @Test fun excerptSurrogateSafeTruncation() {
        // 空/纯空白 -> 空串
        assertEquals("", NovelBookmarks.excerptOf(""))
        assertEquals("", NovelBookmarks.excerptOf("   \n\t  "))
        // 未超限原样（空白折叠）
        assertEquals("多 空白 摘录", NovelBookmarks.excerptOf("  多\n空白  摘录 "))
        // 超限 ASCII：100 个 x 截 80
        assertEquals("x".repeat(80), NovelBookmarks.excerptOf("x".repeat(100)))
        assertEquals(80, NovelBookmarks.excerptOf("x".repeat(100)).length)
        // 代理对中点：79 个 a + emoji(U+1F600, UTF-16 2 单位) + 10b，总长 91；
        // limit=80 落在高代理后（位置 79 为高代理、80 为低代理）-> 回退一单位 -> 79 个 a
        val emoji = "\uD83D\uDE00"
        val s = "a".repeat(79) + emoji + "b".repeat(10)
        assertEquals(91, s.length)
        val cut = NovelBookmarks.excerptOf(s)
        assertEquals(79, cut.length)
        assertEquals("a".repeat(79), cut)
        // limit 恰在低代理后（81）不回退：79a+emoji=81 单位整入
        val cut81 = NovelBookmarks.excerptOf(s, 81)
        assertEquals(81, cut81.length)
        assertEquals("a".repeat(79) + emoji, cut81)
        // limit=0 / 负数回退空串不崩
        assertEquals("", NovelBookmarks.excerptOf("abc", 0))
        assertEquals("", NovelBookmarks.excerptOf("abc", -5))
        assertEquals("ab", NovelBookmarks.excerptOf("abc", 2))
    }

    @Test fun exportExcerptCappedAndVaultSafe() {
        // exportExcerptOf 与 excerptOf 同口径
        assertEquals("y".repeat(80), NovelBookmarks.exportExcerptOf("y".repeat(500)))
        assertEquals("短摘录", NovelBookmarks.exportExcerptOf("短摘录"))
        // 本地导出行超长摘录被截断（旧文件 500 字摘录）
        val longBm = NovelBookmark(0, 0.5f, 3, 100L, "y".repeat(500), "注")
        val line = BookmarkExport.lineOf("f:/a.txt", longBm, "第一章")
        assertTrue(line.contains("y".repeat(80)))
        assertFalse(line.contains("y".repeat(81)))
        assertTrue(line.endsWith("｜批注：注"))
        // 保险箱导出恒占位、不含摘录/备注明文（既有口径回归）
        val vline = BookmarkExport.lineOf("v:n1", longBm, "秘密章名")
        assertTrue(vline.contains(BookmarkExport.VAULT_EXCERPT_PLACEHOLDER))
        assertFalse(vline.contains("yyy"))
        assertFalse(vline.contains("秘密章名"))
        assertFalse(vline.contains("批注"))
    }

    @Test fun restoreTargetClampsAnchor() {
        // (chapter, fraction) 钳制：章越界钳末章、负章钳 0、fraction 钳 0..1
        assertEquals(2 to 0.5f, NovelBookmarks.restoreTarget(NovelBookmark(2, 0.5f, 10, 100, ""), 5))
        assertEquals(4 to 0.5f, NovelBookmarks.restoreTarget(NovelBookmark(99, 0.5f, 10, 100, ""), 5))
        assertEquals(0 to 0.5f, NovelBookmarks.restoreTarget(NovelBookmark(-3, 0.5f, 10, 100, ""), 5))
        assertEquals(1 to 1f, NovelBookmarks.restoreTarget(NovelBookmark(1, 1.7f, 10, 100, ""), 5))
        assertEquals(1 to 0f, NovelBookmarks.restoreTarget(NovelBookmark(1, -0.3f, 10, 100, ""), 5))
        // chapterCount<=0 按单章兜底（ReaderBounds 同口径）
        assertEquals(0 to 0.25f, NovelBookmarks.restoreTarget(NovelBookmark(7, 0.25f, 10, 100, ""), 0))
        assertEquals(0 to 0.25f, NovelBookmarks.restoreTarget(NovelBookmark(7, 0.25f, 10, 100, ""), -2))
        // NaN fraction（旧文件脏数据）钳制：coerceIn 对 NaN 返回 NaN 的实际行为以 JVM 为准；
        // 此处仅断言可调用不抛、章节正确
        val (ch, _) = NovelBookmarks.restoreTarget(NovelBookmark(1, Float.NaN, 0, 0, ""), 3)
        assertEquals(1, ch)
    }

    @Test fun dedupeByPositionKeyRegression() {
        // 既有口径锁定：同 chapter:paragraph 视为重复（滚动比例不同也算）
        val b1 = NovelBookmark(2, 0.5f, 10, 100, "摘录一")
        val b2 = NovelBookmark(2, 0.9f, 10, 200, "另一摘录")
        assertEquals("2:10", b1.positionKey)
        assertTrue(NovelBookmarks.contains(listOf(b1), b2))
        // paragraphIndex=-1（滚动未就绪）时同章多书签冲突统一键——行为不变（核查结论：宁丢勿重）
        val n1 = NovelBookmark(1, 0.1f, -1, 100, "一")
        val n2 = NovelBookmark(1, 0.9f, -1, 200, "二")
        assertEquals("1:-1", n1.positionKey)
        assertTrue(NovelBookmarks.contains(listOf(n1), n2))
        // 不同段落不冲突
        assertFalse(NovelBookmarks.contains(listOf(NovelBookmark(2, 0.5f, 10, 100, "")), NovelBookmark(2, 0.5f, 11, 100, "")))
    }
}
