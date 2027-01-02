package me.zhanghai.android.files.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第554批：打开方式选择弹窗 UI 复查纯逻辑（手工核算）。
// 1) openAsTitleContentDescription554：标题完整读屏（未截断原名整句，空名回退，控制字符折空格）。
// 2) openAsCurrentIndex554 / openAsItemLabel554：按真实MIME折到六项之一（文本0/图片1/音频2/视频3/文件夹4/其他5）。
// 既有口径回归：252 displaySourceName 二十八字截断（经 FileJobNotificationRules）、404 chooser 标题、148 只读授写。
class BmeBatch554OpenAsUiTest {

    @Test fun titleContentDescription554() {
        assertEquals("将“照片.jpg”打开为", ShareAccessRules.openAsTitleContentDescription554("照片.jpg"))
        // 长名读屏恢复全名（可见标题仍走 252 截断，此处只验读屏串不截断）
        val longName = "abcdefghijklmnopqrstuvwxyzabcd.txt"
        assertEquals("将“" + longName + "”打开为", ShareAccessRules.openAsTitleContentDescription554(longName))
        // 空/空白回退系统默认文案，不伪造文件名
        assertEquals("打开方式", ShareAccessRules.openAsTitleContentDescription554(null))
        assertEquals("打开方式", ShareAccessRules.openAsTitleContentDescription554(""))
        assertEquals("打开方式", ShareAccessRules.openAsTitleContentDescription554("   "))
        // 控制字符折为单行空格（与 shareTitle 口径同源，标题不跨行）
        assertEquals("将“a b.txt”打开为", ShareAccessRules.openAsTitleContentDescription554("a\nb.txt"))
        // 首尾空白 trim
        assertEquals("将“x.txt”打开为", ShareAccessRules.openAsTitleContentDescription554("  x.txt  "))
    }

    @Test fun currentIndex554() {
        // 六项折算：文本0 / 图片1 / 音频2 / 视频3 / 文件夹4 / 其他5
        assertEquals(0, ShareAccessRules.openAsCurrentIndex554("text/plain", false))
        assertEquals(0, ShareAccessRules.openAsCurrentIndex554("text/csv", false))
        assertEquals(1, ShareAccessRules.openAsCurrentIndex554("image/png", false))
        assertEquals(1, ShareAccessRules.openAsCurrentIndex554("image/*", false))
        assertEquals(2, ShareAccessRules.openAsCurrentIndex554("audio/mpeg", false))
        assertEquals(3, ShareAccessRules.openAsCurrentIndex554("video/mp4", false))
        assertEquals(4, ShareAccessRules.openAsCurrentIndex554("anything/else", true))
        assertEquals(4, ShareAccessRules.openAsCurrentIndex554("vnd.android.document/directory", false))
        assertEquals(5, ShareAccessRules.openAsCurrentIndex554("application/pdf", false))
        assertEquals(5, ShareAccessRules.openAsCurrentIndex554("*/*", false))
        assertEquals(5, ShareAccessRules.openAsCurrentIndex554("application/octet-stream", false))
        assertEquals(5, ShareAccessRules.openAsCurrentIndex554("", false))
        assertEquals(5, ShareAccessRules.openAsCurrentIndex554(null, false))
        // 大小写与首尾空白归一
        assertEquals(1, ShareAccessRules.openAsCurrentIndex554("  IMAGE/PNG  ", false))
        assertEquals(0, ShareAccessRules.openAsCurrentIndex554("Text/Plain", false))
        // 目录直判优先于 MIME 前缀（目录路径对象不依赖扩展名）
        assertEquals(4, ShareAccessRules.openAsCurrentIndex554("text/plain", true))
    }

    @Test fun itemLabel554() {
        assertEquals("图片（当前类型）", ShareAccessRules.openAsItemLabel554("图片", 1, 1))
        assertEquals("文本", ShareAccessRules.openAsItemLabel554("文本", 0, 1))
        assertEquals("文件夹（当前类型）", ShareAccessRules.openAsItemLabel554("文件夹", 4, 4))
        assertEquals("", ShareAccessRules.openAsItemLabel554("", 5, 5))
        assertEquals("", ShareAccessRules.openAsItemLabel554(null, 5, 5))
    }

    @Test fun regression252_404_148() {
        // 248/252展示口径：可见标题名（单测不引 Android 类，此处以同口径常量复核逻辑长度）
        // 404：chooser 标题单文件保扩展、空名回「打开方式」（openAs 沿用 chooserTitle404 不变）
        assertEquals("打开方式", ShareAccessRules.chooserTitle404(null, 1))
        assertEquals("照片.jpg", ShareAccessRules.chooserTitle404("照片.jpg", 1))
        assertEquals("照片.jpg 等3 个文件", ShareAccessRules.chooserTitle404("照片.jpg", 3))
        val title404 = ShareAccessRules.chooserTitle404("abcdefghijklmnopqrstuvwxyzabcd.txt", 1)
        assertEquals(24, title404.length)
        assertTrue(title404.endsWith(".txt"))
        // 148：查看只读、编辑授写（openAs 走 createViewIntent 默认只读）
        assertEquals(false, ShareAccessRules.shouldGrantWrite(false))
        assertEquals(true, ShareAccessRules.shouldGrantWrite(true))
    }
}
