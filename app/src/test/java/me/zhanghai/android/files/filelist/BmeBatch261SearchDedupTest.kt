package me.zhanghai.android.files.filelist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch261SearchDedupTest {

    @Test fun toolbarTitleHiddenWhileSearchExpanded() {
        // 展开时收起固定标题只留搜索框，收起恢复
        assertFalse(SearchFilter.shouldShowToolbarTitle(true))
        assertTrue(SearchFilter.shouldShowToolbarTitle(false))
    }

    @Test fun subtitleWhileSearchingOnlyWhenCollapsed() {
        // 展开态不显副标题计数（搜索框即上下文），收起且搜索中保留
        assertFalse(SearchFilter.shouldShowSubtitleWhileSearching(true, true))
        assertTrue(SearchFilter.shouldShowSubtitleWhileSearching(false, true))
        assertFalse(SearchFilter.shouldShowSubtitleWhileSearching(false, false))
        assertFalse(SearchFilter.shouldShowSubtitleWhileSearching(true, false))
    }

    @Test fun searchedEmptyClearsSubtitleOnlyOnSuccess() {
        // 搜索无命中且成功加载时清空副标题，空状态单行提示唯一；有命中、非搜索、加载或失败不误清
        assertTrue(SearchFilter.searchedEmptyShouldClearSubtitle(true, 0, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(true, 3, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(false, 0, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(true, 0, false))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(true, 1, true))
    }
}
