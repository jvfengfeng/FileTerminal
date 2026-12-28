package me.zhanghai.android.files.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch166ExtensionRulesTest {

    @Test fun basicAndCase() {
        assertEquals("txt", FileExtensionRules.extensionOf("book.TXT"))
        assertEquals("epub", FileExtensionRules.extensionOf("a.EPUB"))
        assertEquals("", FileExtensionRules.extensionOf("README"))
        assertTrue(FileExtensionRules.hasExtension("x.pdf"))
        assertFalse(FileExtensionRules.hasExtension("README"))
    }

    @Test fun hiddenAndTrailingDot() {
        assertEquals("", FileExtensionRules.extensionOf(".gitignore")) // 点在首字符后，无扩展名
        assertEquals("", FileExtensionRules.extensionOf("file.")) // 末尾点号空扩展名
        assertEquals("txt", FileExtensionRules.extensionOf(".hidden.txt")) // 隐藏文件带真扩展名仍识别
    }

    @Test fun doubleExtensionTakesLast() {
        assertEquals("gz", FileExtensionRules.extensionOf("a.tar.gz"))
        assertEquals("zip", FileExtensionRules.extensionOf("a.epub.zip"))
        assertEquals("txt", FileExtensionRules.extensionOf("dir.with.dots/file.txt"))
        assertEquals("", FileExtensionRules.extensionOf("dir.with.dots/file"))
    }

    @Test fun classifierAlignsWithRules() {
        assertTrue(MediaFileClassifier.isNovelFile("BOOK.TXT"))
        assertFalse(MediaFileClassifier.isNovelFile(".txt")) // 纯点文件无扩展名，不进小说阅读器
        assertTrue(MediaFileClassifier.isPdfFile("Doc.PDF"))
        assertFalse(MediaFileClassifier.isPdfFile("noext"))
        assertTrue(FileExtensionRules.extMatches("a.MP4", MediaFileClassifier.VIDEO_EXTS))
    }
}
