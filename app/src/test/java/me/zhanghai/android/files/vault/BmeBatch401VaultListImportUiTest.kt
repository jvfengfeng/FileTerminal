package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第401批 保险箱条目列表与导入入口 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch401VaultListImportUiTest {

    @Test fun emptyGuideButtonText() {
        // 空状态引导钮与顶栏新建文件夹入口同名（新建文件夹共5字），根与子目录同口径
        assertEquals("新建文件夹", VaultSearch.emptyGuideButtonText401())
        assertEquals(5, VaultSearch.emptyGuideButtonText401().length)
    }

    @Test fun emptyGuideGateRegression() {
        // 第368批门控回归：仅文件夹空且非搜索空时给引导
        assertTrue(VaultSearch.emptyStateHasIngestGuide368(true, false))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(false, false))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(true, true))
        assertFalse(VaultSearch.emptyStateHasIngestGuide368(false, true))
    }

    @Test fun emptyHintsDistinguishRootAndChild() {
        // 根空回移入说明（33字含换行）、子空回导入入口说明（30字含换行），锁定态不走此分支
        val root = VaultSearch.vaultFolderEmptyHint(true)
        assertEquals("保险箱是空的\n在文件管理器中长按选择文件夹或文件，点“移入保险箱”", root)
        assertEquals(33, root.length)
        assertTrue(root.contains("移入保险箱"))
        val child = VaultSearch.vaultFolderEmptyHint(false)
        assertEquals("这个文件夹是空的\n点右上角菜单导入文件，或返回上级文件夹查看", child)
        assertEquals(30, child.length)
        assertTrue(child.contains("导入文件"))
    }

    @Test fun rowInfoRegression() {
        // 第81/246批行信息回归：文件夹副行、搜索态统计行只报占用
        assertEquals("文件夹 · 3 项", VaultRowInfo.baseLine(true, 3, "", ""))
        assertEquals("明文 1.0 KB · 密文 1.1 KB", VaultRowInfo.statsLineWithoutCounts("1.0 KB", "1.1 KB"))
        assertTrue(VaultRowInfo.hasBaseLine(true, "", ""))
    }
}
