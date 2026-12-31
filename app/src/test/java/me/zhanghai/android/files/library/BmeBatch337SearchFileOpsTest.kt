package me.zhanghai.android.files.library

import me.zhanghai.android.files.filejob.FileJobNotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第337批 搜索结果与文件操作对话框 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch337SearchFileOpsTest {

    @Test fun confirmNameVariants() {
        // 短名原样；恰 28 原样；长名保尾段加短扩展名共 28；无扩展名长名尾截共 28；空回空串
        assertEquals("a.txt", DialogText.confirmNameText337("a.txt"))
        assertEquals("", DialogText.confirmNameText337(null))
        assertEquals("", DialogText.confirmNameText337("  "))
        val exact = "1234567890123456789012345678"
        assertEquals(28, exact.length)
        assertEquals(exact, DialogText.confirmNameText337(exact))
        val withExt = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, withExt.length)
        val shown = DialogText.confirmNameText337(withExt)
        assertEquals("\u2026nopqrstuvwxyz0123456789.jpg", shown)
        assertEquals(28, shown.length)
        assertTrue(shown.endsWith(".jpg"))
        val noExt = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals("\u2026pqrstuvwxyz0123456789ABCDEF", DialogText.confirmNameText337(noExt))
    }

    @Test fun baseLineRegression() {
        // 回归：预览行同口径与搜索副标题去重、多文件进度只报尾段名口径不变
        assertEquals("a.txt", DialogText.previewNameText("a.txt"))
        assertEquals("", FileJobNotificationRules.multiFileProgressText("a.txt", 1, 1))
        assertEquals("b.txt", FileJobNotificationRules.multiFileProgressText("/x/y/b.txt", 5, 2))
    }
}
