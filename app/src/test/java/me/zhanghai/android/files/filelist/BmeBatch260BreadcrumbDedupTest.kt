package me.zhanghai.android.files.filelist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch260BreadcrumbDedupTest {

    @Test fun rootTrailItemHiddenWhenFirstTrailNameMatchesRoot() {
        // 根名与面包屑首项同名时根条目不双显
        assertFalse(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("存储", "Download")))
        // 去空白后同名同样去重
        assertFalse(FileListDisplayRules.shouldShowRootTrailItem(" 存储 ", listOf("存储")))
        // 首项不同名时根条目保留
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("存储", listOf("Download", "Files")))
        // 空轨迹或空根名保留原样，不误伤
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("存储", emptyList()))
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("", listOf("存储")))
        assertTrue(FileListDisplayRules.shouldShowRootTrailItem("   ", listOf("存储")))
    }

    @Test fun navigateUpMenuHiddenWhenBreadcrumbCanNavigateUp() {
        // 面包屑可返回上级时菜单返回上级项隐藏，只留一处入口
        assertFalse(FileListDisplayRules.shouldShowNavigateUpMenuItem(true))
        // 面包屑不可返回上级（已在顶层）时菜单项保留为唯一入口
        assertTrue(FileListDisplayRules.shouldShowNavigateUpMenuItem(false))
    }
}
