package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第502批：文件列表搜索界面三态呈现纯逻辑（手工核算）。
// 1) 副标题显隐：展开搜索恒藏计数行、收起且搜索中保留、非搜索不显搜索计数（与 shouldShowSubtitleWhileSearching 同源接线）。
// 2) 去抖改词防残留：改词为空且搜索中须 stopSearching；非搜索改词空不动作；有词不动作。
// 3) 搜索结果副行所属目录：根目录直属为空串；短父路径原样；超 40 字保尾截断；副行拼接空段过滤、根目录只有时间大小段。
// 既有口径锁死：空状态三态文案、计数钳制、searchedEmpty 清副标题、隐藏文件专属提示、长词空提示截断。
class BmeBatch502FileSearchUiTest {

    @Test fun searchSubtitleVisibility502() {
        // 手工核算：展开+搜索藏；收起+搜索显；收起+非搜索不显搜索计数；展开+非搜索不显。
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(true, true))
        assertTrue(SearchFilter.shouldShowSearchSubtitle502(false, true))
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(false, false))
        assertFalse(SearchFilter.shouldShowSearchSubtitle502(true, false))
        // 与第261批旧谓词同源对照
        assertFalse(SearchFilter.shouldShowSubtitleWhileSearching(true, true))
        assertTrue(SearchFilter.shouldShowSubtitleWhileSearching(false, true))
    }

    @Test fun blankQueryStopsSearching502() {
        // 手工核算：搜索中改空须停；非搜索改空不动作；搜索中有词不动作。
        assertTrue(SearchFilter.blankQueryShouldStopSearching502(true, true))
        assertFalse(SearchFilter.blankQueryShouldStopSearching502(false, true))
        assertFalse(SearchFilter.blankQueryShouldStopSearching502(true, false))
        assertFalse(SearchFilter.blankQueryShouldStopSearching502(false, false))
    }

    @Test fun parentPathLine502() {
        // 手工核算：空/null/根/全斜杠回空串；短路径原样；尾斜杠去除；超长保尾（…加尾 39 字共 40 字）。
        assertEquals("", SearchFilter.parentPathLine502(null))
        assertEquals("", SearchFilter.parentPathLine502(""))
        assertEquals("", SearchFilter.parentPathLine502("/"))
        assertEquals("", SearchFilter.parentPathLine502("///"))
        assertEquals("/storage/emulated/0/Download", SearchFilter.parentPathLine502("/storage/emulated/0/Download"))
        assertEquals("/storage/emulated/0/Download", SearchFilter.parentPathLine502("/storage/emulated/0/Download/"))
        val longPath502 = "/" + "a".repeat(50)
        assertEquals(51, longPath502.length)
        val clipped502 = SearchFilter.parentPathLine502(longPath502)
        assertEquals(40, clipped502.length)
        assertTrue(clipped502.startsWith("…"))
        assertTrue(clipped502.endsWith("a".repeat(39)))
        // 恰 40 字原样
        val exact40 = "/" + "b".repeat(39)
        assertEquals(exact40, SearchFilter.parentPathLine502(exact40))
    }

    @Test fun searchResultDescription502() {
        // 手工核算：目录加时间大小三段连接；根目录只有时间大小；空时间大小只有目录；全空回空串；加密目录只有目录加加密标记作基础段。
        assertEquals("/a/b · 2024-01-01 · 1.0 KB", SearchFilter.searchResultDescription502("/a/b", "2024-01-01 · 1.0 KB", " · "))
        assertEquals("2024-01-01 · 1.0 KB", SearchFilter.searchResultDescription502("/", "2024-01-01 · 1.0 KB", " · "))
        assertEquals("/a/b", SearchFilter.searchResultDescription502("/a/b", "", " · "))
        assertEquals("", SearchFilter.searchResultDescription502(null, null, " · "))
        assertEquals("/a/b · 加密", SearchFilter.searchResultDescription502("/a/b", "加密", " · "))
        assertEquals("加密", SearchFilter.searchResultDescription502("/", "加密", " · "))
    }

    @Test fun existingCountAndEmptyStates502() {
        // 手工核算既有口径：计数钳制（负值归零、超总量钳总量）；未筛只报总数、筛选报符合数；
        // 搜索无命中清副标题三态；空状态三类文案；长词截断 24 字首 11 尾 12。
        assertEquals(0, SearchFilter.clampShown(-3, 5))
        assertEquals(5, SearchFilter.clampShown(9, 5))
        assertEquals("共 5 项", SearchFilter.countLine(5, 5, SearchFilter.Filter()))
        assertEquals("符合 2 / 共 5 项", SearchFilter.countLine(2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertTrue(SearchFilter.searchedEmptyShouldClearSubtitle(true, 0, true))
        assertFalse(SearchFilter.searchedEmptyShouldClearSubtitle(true, 0, false))
        assertEquals("没有找到「月报」。换个关键词，或清除搜索查看全部文件。", SearchFilter.emptyHint(true, false, "月报"))
        assertEquals("这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。", SearchFilter.emptyHint(false, false, ""))
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", SearchFilter.hiddenOnlyEmptyHint())
        val long25 = "abcdefghijklmnopqrstuvwxy"
        assertEquals(24, SearchFilter.emptyHintQuery349(long25).length)
    }
}
