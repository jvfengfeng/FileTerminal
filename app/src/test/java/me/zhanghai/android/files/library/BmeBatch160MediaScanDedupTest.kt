package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch160MediaScanDedupTest {

    @Test fun imageMajorityJudgment() {
        assertTrue(MediaScanDedupRules.isImageMajority(1, 0))
        assertTrue(MediaScanDedupRules.isImageMajority(2, 2))
        assertTrue(MediaScanDedupRules.isImageMajority(5, 3))
        assertFalse(MediaScanDedupRules.isImageMajority(0, 0))
        assertFalse(MediaScanDedupRules.isImageMajority(1, 2))
        assertFalse(MediaScanDedupRules.isImageMajority(0, 5))
        // 负数钳制
        assertFalse(MediaScanDedupRules.isImageMajority(-3, -1))
    }

    @Test fun countKindsMatchesExistingRule() {
        // 3 图 + 1 子目录(=2) + 1 其他文件 = images 3 / others 3 -> 判定 true
        val names = listOf("a.jpg", "b.png", "c.webp", "sub", "readme.txt")
        val dirs = listOf(false, false, false, true, false)
        val imgs = listOf(true, true, true, false, false)
        val counted = MediaScanDedupRules.countKinds(names, dirs, imgs)
        assertEquals(Pair(3, 3), counted)
        assertTrue(MediaScanDedupRules.isImageMajority(counted.first, counted.second))
        // 隐藏名跳过，._ 前缀不计图片
        val names2 = listOf(".hidden.jpg", "._a.jpg", "real.png")
        val dirs2 = listOf(false, false, false)
        val imgs2 = listOf(true, true, true)
        val counted2 = MediaScanDedupRules.countKinds(names2, dirs2, imgs2)
        assertEquals(Pair(1, 1), counted2)
        // flags 长度不一致时安全归类：目录与图片皆 false
        val counted3 = MediaScanDedupRules.countKinds(listOf("a.jpg"), listOf(true, false), listOf(true))
        assertEquals(Pair(0, 1), counted3)
    }

    @Test fun shouldReuseListing() {
        assertTrue(MediaScanDedupRules.shouldReuseListing(1))
        assertTrue(MediaScanDedupRules.shouldReuseListing(100))
        assertFalse(MediaScanDedupRules.shouldReuseListing(0))
        assertFalse(MediaScanDedupRules.shouldReuseListing(-2))
    }
}
