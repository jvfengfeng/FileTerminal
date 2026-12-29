package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第204批：漫画页序与预加载边界纯逻辑单测（断言手工复算）。
class BmeBatch204MangaPageOrderTest {

    @Test fun naturalOrderAsciiNumericRunsOnly() {
        // 手工复算：ASCII 数值段照常（零填充混排、超长数字串按长度后字典序不转数值、无溢出面）
        assertEquals(
            listOf("page1.png", "page2.png", "page02.png", "page3.png", "page10.png", "page20.png"),
            listOf("page10.png", "page2.png", "page02.png", "page1.png", "page20.png", "page3.png").sortedWith(NaturalOrder)
        )
        assertTrue(NaturalOrder.compare("page2.png", "page10.png") < 0)
        assertTrue(NaturalOrder.compare("p99999999999999999999.png", "p100000000000000000000.png") < 0)
        assertTrue(NaturalOrder.compare("p100000000000000000000.png", "p99999999999999999999.png") > 0)
        // 非 ASCII 十进制数字（阿拉伯-印度 U+0663）不进数值段：按普通字符定序，码点大于 ASCII 数字字符
        assertTrue(NaturalOrder.compare("page3.png", "page\u0663.png") < 0)
        assertTrue(NaturalOrder.compare("page\u0663.png", "page3.png") > 0)
        assertEquals(0, NaturalOrder.compare("page\u0663.png", "page\u0663.png"))
        // 嵌套路径：目录段先按自然序定序，数值文件在子目录名之前（'2' 小于 's' 的小写比较口径）
        assertEquals(
            listOf("a/2.jpg", "a/10.jpg", "a/sub/1.jpg", "b/1.jpg"),
            listOf("b/1.jpg", "a/sub/1.jpg", "a/10.jpg", "a/2.jpg").sortedWith(NaturalOrder)
        )
    }

    @Test fun preloadWindowsHandChecked() {
        // 手工复算（既有口径回归锁）：单页当前 0 共 10 页 -> 后 2 页；跳页当前 8 -> 仅剩 9 页 1 页；条漫视口首 5 -> 后 3 页
        assertEquals(listOf(1, 2), MangaPreload.pagesForPager(0, 1, 10, false))
        assertEquals(listOf(9), MangaPreload.pagesForPager(8, 1, 10, false))
        assertEquals(listOf(6, 7, 8), MangaPreload.pagesForStrip(5, 10))
        assertEquals(emptyList<Int>(), MangaPreload.pagesForStrip(9, 10))
        // 已缓存页不重复预加载；越界页过滤
        assertEquals(listOf(2), MangaPreload.missingPages(listOf(1, 2, 99), setOf(1), 10))
    }
}
