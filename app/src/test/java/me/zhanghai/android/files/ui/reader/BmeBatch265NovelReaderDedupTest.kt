package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch265NovelReaderDedupTest {

    @Test fun chapterSubtitleSuppressedWhileBodyTitleVisible() {
        // 手工核算：正文大标题在屏期间抑制顶栏副行（书名行不受影响），滚出屏幕后副行恢复
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", true, false))
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", false, false))
        // 翻章提示期同样抑制（既有互斥口径复核）
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", false, true))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", true, true))
    }

    @Test fun chapterSubtitleEmptyCasesStayHidden() {
        // 章名空或与书名相同：任何参数组合恒不显示副行（subtitleText 口径复核）
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "", false, false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "", true, false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("第一章", "第一章", false, false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("第一章", "第一章", true, false))
        // 书名为空、章名非空时正文标题滚出后显示副行（既有口径复核）
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("", "第一章", false, false))
    }

    @Test fun threeArgSubtitleGateUnchanged() {
        // 既有三参版口径复核（第235批）：提示期抑制，其余沿用 subtitleText
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", true))
        assertTrue(NovelTopInfo.shouldShowChapterSubtitle("书名", "第 2 章 风起", false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("第一章", "第一章", false))
        assertFalse(NovelTopInfo.shouldShowChapterSubtitle("书名", "", false))
    }
}
