package me.zhanghai.android.files.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第188批：IME 边界纯逻辑单测（断言手工复算）。resize 清单与 Manifest adjustResize 七项对齐；组合输入期间不搜、上屏后搜、清空可提交。
class BmeBatch188ImeTest {

    @Test fun resizeActivitiesAlignedWithManifest() {
        // Manifest 七项：Manga/Pdf/Novel/MediaLibrary/Player/Vault
        assertEquals(7, ImeConfirmPolicy.RESIZE_ACTIVITIES.size)
        assertTrue(ImeConfirmPolicy.needsResize("VaultActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("NovelReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("MediaLibraryActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PlayerActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("MangaReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("PdfReaderActivity"))
        assertTrue(ImeConfirmPolicy.needsResize("TextEditorActivity"))
        assertFalse(ImeConfirmPolicy.needsResize("TrashActivity"))
        assertFalse(ImeConfirmPolicy.needsResize("FileListActivity"))
    }

    @Test fun composingBlocksSearchCommit() {
        // 拼音组合中（isComposing=true）不提交搜索词；组合结束提交；清空为空串也可提交（回空态）
        assertFalse(ImeConfirmPolicy.shouldCommitSearchText(true))
        assertFalse(ImeConfirmPolicy.shouldRunSearchOnValueChange(true, 3))
        assertFalse(ImeConfirmPolicy.isSearchKeywordRunnable(true, "abc"))
        assertTrue(ImeConfirmPolicy.shouldCommitSearchText(false))
        assertTrue(ImeConfirmPolicy.shouldRunSearchOnValueChange(false, 3))
        assertTrue(ImeConfirmPolicy.isSearchKeywordRunnable(false, "abc"))
        // 空文本不触发搜索（length 0 或纯空白）；非空可搜
        assertFalse(ImeConfirmPolicy.shouldRunSearchOnValueChange(false, 0))
        assertFalse(ImeConfirmPolicy.isSearchKeywordRunnable(false, "   "))
        assertFalse(ImeConfirmPolicy.isSearchKeywordRunnable(false, ""))
    }
}
