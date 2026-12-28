package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch160LargeDirSortTest {

    @Test fun thresholdJudgment() {
        assertEquals(2000, LargeDirSortRules.LARGE_LIST_THRESHOLD)
        assertFalse(LargeDirSortRules.usePrecomputedKeys(0))
        assertFalse(LargeDirSortRules.usePrecomputedKeys(1999))
        assertTrue(LargeDirSortRules.usePrecomputedKeys(2000))
        assertTrue(LargeDirSortRules.usePrecomputedKeys(10000))
        // 负数钳制为 0 后不启用
        assertFalse(LargeDirSortRules.usePrecomputedKeys(-5))
    }

    @Test fun unimportantNameMatchesExistingPrefixes() {
        assertTrue(LargeDirSortRules.isUnimportantName(".hidden"))
        assertTrue(LargeDirSortRules.isUnimportantName("#tag"))
        assertFalse(LargeDirSortRules.isUnimportantName("report.txt"))
        assertFalse(LargeDirSortRules.isUnimportantName(""))
        // 中缀点号不算前缀
        assertFalse(LargeDirSortRules.isUnimportantName("a.b"))
    }

    @Test fun buildKeyRanks() {
        val dirKey = LargeDirSortRules.buildKey(false, true, "/sdcard/a")
        assertEquals(0, dirKey.unimportantRank)
        assertEquals(0, dirKey.isDirectoryRank)
        assertEquals("/sdcard/a", dirKey.pathText)
        val fileKey = LargeDirSortRules.buildKey(true, false, "/sdcard/b")
        assertEquals(1, fileKey.unimportantRank)
        assertEquals(1, fileKey.isDirectoryRank)
        assertEquals("/sdcard/b", fileKey.pathText)
    }

    @Test fun compareKeysOrder() {
        val normalDir = LargeDirSortRules.buildKey(false, true, "/x")
        val normalFile = LargeDirSortRules.buildKey(false, false, "/a")
        val importantFile = LargeDirSortRules.buildKey(true, false, "/a")
        // 目录位先于路径文本：目录小于文件即使路径更大
        assertTrue(LargeDirSortRules.compareKeys(normalDir, normalFile) < 0)
        assertTrue(LargeDirSortRules.compareKeys(normalFile, normalDir) > 0)
        // 重要性位先于目录位
        assertTrue(LargeDirSortRules.compareKeys(normalFile, importantFile) < 0)
        // 同位时按路径文本
        val p1 = LargeDirSortRules.buildKey(false, false, "/b")
        val p2 = LargeDirSortRules.buildKey(false, false, "/a")
        assertTrue(LargeDirSortRules.compareKeys(p2, p1) < 0)
        assertEquals(0, LargeDirSortRules.compareKeys(p1, LargeDirSortRules.buildKey(false, false, "/b")))
    }

    @Test fun applyOrderFlipsWhenDescending() {
        assertEquals(5, LargeDirSortRules.applyOrder(5, false))
        assertEquals(-5, LargeDirSortRules.applyOrder(5, true))
        assertEquals(-3, LargeDirSortRules.applyOrder(-3, false))
        assertEquals(3, LargeDirSortRules.applyOrder(-3, true))
        assertEquals(0, LargeDirSortRules.applyOrder(0, true))
    }
}
