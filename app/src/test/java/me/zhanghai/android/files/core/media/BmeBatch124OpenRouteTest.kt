package me.zhanghai.android.files.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch124OpenRouteTest {

    @Test fun tsIsNotVideoAnymore() {
        // .ts 已从视频扩展名摘除：分类器不称视频（与本地 mime=application/typescript 走文本编辑器一致）
        assertFalse(MediaFileClassifier.isVideoName("movie.ts"))
        assertFalse(MediaFileClassifier.isVideoName("MOVIE.TS"))
        assertFalse(OpenRouteGuard.isVideoRouteExtension("ts"))
        // 媒体库分类：.ts 不再登记为视频（此前登记视频却点击进文本编辑器）
        assertNull(MediaFileClassifier.mediaLibraryTypeOf("movie.ts", ""))
        assertFalse(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_VIDEO, "movie.ts"))
    }

    @Test fun otherVideoExtsStillVideo() {
        assertTrue(MediaFileClassifier.isVideoName("a.mp4"))
        assertTrue(MediaFileClassifier.isVideoName("A.MKV"))
        assertTrue(MediaFileClassifier.isVideoName("a.avi"))
        assertTrue(OpenRouteGuard.isVideoRouteExtension("mp4"))
        assertEquals(MediaTypes.TYPE_VIDEO, MediaFileClassifier.mediaLibraryTypeOf("a.mp4", ""))
    }

    @Test fun audioRouteExtensions() {
        assertTrue(OpenRouteGuard.isAudioRouteExtension("mp3"))
        assertTrue(OpenRouteGuard.isAudioRouteExtension("flac"))
        assertTrue(OpenRouteGuard.isAudioRouteExtension("m4a"))
        assertFalse(OpenRouteGuard.isAudioRouteExtension("mp4"))
        assertFalse(OpenRouteGuard.isAudioRouteExtension("ts"))
        assertFalse(OpenRouteGuard.isAudioRouteExtension(""))
    }

    @Test fun doubleExtensionUsesLast() {
        // 双扩展名取最后一个：x.tar.gz 不是视频、a.txt.mp4 是视频（与 extensionOf 既有口径一致，改名后按新名即时判定无缓存）
        assertEquals("gz", MediaFileClassifier.extensionOf("x.tar.gz"))
        assertFalse(MediaFileClassifier.isVideoName("x.tar.gz"))
        assertTrue(MediaFileClassifier.isVideoName("a.txt.mp4"))
        assertTrue(MediaFileClassifier.isVideoName("archive.cbz.mp4"))
    }

    @Test fun noExtensionAndCaseAndDotfile() {
        assertEquals("", MediaFileClassifier.extensionOf("README"))
        assertFalse(MediaFileClassifier.isVideoName("README"))
        assertFalse(MediaFileClassifier.isNovelFile("README"))
        assertEquals("pdf", MediaFileClassifier.extensionOf("A.PDF"))
        assertTrue(MediaFileClassifier.isPdfFile("A.PDF"))
        // 点文件不当作有扩展名之外的类型（.gitignore 扩展名段为 gitignore，非媒体）
        assertNull(MediaFileClassifier.mediaLibraryTypeOf(".gitignore", ""))
    }
}
