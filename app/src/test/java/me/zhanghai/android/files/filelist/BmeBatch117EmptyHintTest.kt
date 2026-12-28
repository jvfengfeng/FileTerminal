package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.vault.VaultSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch117EmptyHintTest {

    @Test fun fileListEmptyHintDistinguishesStates() {
        // 搜索关键词无命中：带关键词回显与下一步，trim 后回显
        assertEquals(
            "没有找到「报告」。换个关键词，或清除搜索查看全部文件。",
            SearchFilter.emptyHint(true, false, " 报告 ")
        )
        // 关键词优先于筛选：同时有查询与筛选时按关键词口径
        assertEquals(
            "没有找到「x」。换个关键词，或清除搜索查看全部文件。",
            SearchFilter.emptyHint(true, true, "x")
        )
        // 仅筛选无结果（无关键词）：筛选口径
        assertEquals(
            "没有符合筛选条件的文件。调整筛选或清除筛选试试。",
            SearchFilter.emptyHint(true, true, "")
        )
        assertEquals(
            "没有符合筛选条件的文件。调整筛选或清除筛选试试。",
            SearchFilter.emptyHint(true, true, null)
        )
        // 真空文件夹（非搜索）：下一步指向新建/移动入口
        assertEquals(
            "这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。",
            SearchFilter.emptyHint(false, false, "")
        )
        // 非搜索态即使残留查询串也按真空口径（界面计时由 isSearching 决定）
        assertEquals(
            "这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。",
            SearchFilter.emptyHint(false, true, "报告")
        )
        // 搜索中但空查询且无筛选：落真空口径，不误报搜不到
        assertEquals(
            "这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。",
            SearchFilter.emptyHint(true, false, "   ")
        )
    }

    @Test fun vaultSearchEmptyHint() {
        // 空关键词：下一步提示（与既有文案一致）
        assertEquals(
            "输入关键词，在保险箱全部文件夹中按文件名搜索",
            VaultSearch.searchEmptyHint("")
        )
        assertEquals(
            "输入关键词，在保险箱全部文件夹中按文件名搜索",
            VaultSearch.searchEmptyHint(null)
        )
        // 关键词无命中：回显 trim 后关键词
        assertEquals(
            "没有找到匹配「月报」的文件。换个关键词，或返回浏览查看全部文件。",
            VaultSearch.searchEmptyHint(" 月报 ")
        )
    }

    @Test fun vaultFolderEmptyHintRootVsSub() {
        assertEquals(
            "保险箱是空的\n在文件管理器中长按选择文件夹或文件，点“移入保险箱”",
            VaultSearch.vaultFolderEmptyHint(true)
        )
        assertEquals(
            "这个文件夹是空的\n点右上角菜单导入文件，或返回上级文件夹查看",
            VaultSearch.vaultFolderEmptyHint(false)
        )
        // 子文件夹文案不再误报「保险箱是空的」
        assertTrue(!VaultSearch.vaultFolderEmptyHint(false).startsWith("保险箱是空的"))
    }
}
