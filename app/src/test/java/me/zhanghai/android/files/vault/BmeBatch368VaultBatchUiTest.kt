package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch368VaultBatchUiTest {

    @Test fun dangerousActionGate() {
        assertTrue(VaultRowInfo.hasDangerousSelectionAction368(1))
        assertTrue(VaultRowInfo.hasDangerousSelectionAction368(12))
        assertFalse(VaultRowInfo.hasDangerousSelectionAction368(0))
        assertFalse(VaultRowInfo.hasDangerousSelectionAction368(-3))
    }

    @Test fun selectionCountLine() {
        assertEquals("已选择 0 项", VaultRowInfo.selectionCountLine368(0))
        assertEquals("已选择 1 项", VaultRowInfo.selectionCountLine368(1))
        assertEquals("已选择 25 项", VaultRowInfo.selectionCountLine368(25))
        assertEquals("已选择 0 项", VaultRowInfo.selectionCountLine368(-7))
    }

    @Test fun emptyGuideGate() {
        assertTrue(VaultSearch.emptyStateHasIngestGuide368(true, false))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(false, false))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(true, true))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(false, true))
    }

    @Test fun emptyHintUnchanged() {
        assertEquals("保险箱是空的\n在文件管理器中长按选择文件夹或文件，点“移入保险箱”", VaultSearch.vaultFolderEmptyHint(true))
        assertEquals("这个文件夹是空的\n点右上角菜单导入文件，或返回上级文件夹查看", VaultSearch.vaultFolderEmptyHint(false))
    }

    @Test fun selectionResidentUnchanged() {
        assertEquals(listOf("移动到…"), VaultRowInfo.selectionResidentLabels())
        assertEquals("文件夹 · 3 项", VaultRowInfo.baseLine(true, 3, "", ""))
    }
}
