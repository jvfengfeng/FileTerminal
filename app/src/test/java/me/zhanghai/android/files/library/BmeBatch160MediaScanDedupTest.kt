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
        // CI #278 复算：两项均以点开头（隐藏名 ".hidden.jpg" 与 "._a.jpg"）先于 ._ 图片判定
        // 被隐藏分支跳过、不进入 images 与 others；仅 real.png 计图片，故正确计数为 Pair(1, 0)。
        // 原断言 Pair(1, 1) 系误把 ._ 项计入 others，与既有 MediaScanner 隐藏跳过优先口径不符。
        val names2 = listOf(".hidden.jpg", "._a.jpg", "real.png")
        val dirs2 = listOf(false, false, false)
        val imgs2 = listOf(true, true, true)
        val counted2 = MediaScanDedupRules.countKinds(names2, dirs2, imgs2)
        assertEquals(Pair(1, 0), counted2)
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
