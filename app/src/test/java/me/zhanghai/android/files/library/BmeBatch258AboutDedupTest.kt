package me.zhanghai.android.files.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch258AboutDedupTest {

    @Test fun versionTitleHiddenWhenValuePresent() {
        // 副行为 app_version（版本号加括号内构建号）时标题行隐藏，只留数值一行
        assertFalse(AboutInfoDedup.shouldShowVersionTitle("1.10.144 (299)"))
        // 副行空时才回退显示标题行，避免版本行整段空白
        assertTrue(AboutInfoDedup.shouldShowVersionTitle(""))
        assertTrue(AboutInfoDedup.shouldShowVersionTitle("   "))
    }

    @Test fun authorRepoRowHiddenWhenAppRepoVisible() {
        // 应用仓库行可见时作者区同指上游仓库的第二行隐藏，避免两个 GitHub 入口双显
        assertFalse(AboutInfoDedup.shouldShowAuthorRepoRow(true))
        // 应用仓库行不可见时作者行保留为唯一仓库入口
        assertTrue(AboutInfoDedup.shouldShowAuthorRepoRow(false))
    }
}
