package me.zhanghai.android.files.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFileClassifierTest {
    @Test fun pdfExtensionCaseInsensitive() {
        assertTrue(MediaFileClassifier.isPdfFile("a.pdf"))
        assertTrue(MediaFileClassifier.isPdfFile("A.PDF"))
        assertTrue(MediaFileClassifier.isPdfFile("dir/a.PdF"))
        assertFalse(MediaFileClassifier.isPdfFile("a.pdfx"))
        assertFalse(MediaFileClassifier.isPdfFile("pdf"))
        assertFalse(MediaFileClassifier.isPdfFile("a.txt"))
    }

    @Test fun matchesPdfType() {
        assertTrue(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_PDF, "a.pdf"))
        assertTrue(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_PDF, "A.PDF"))
        // PDF type relies on name only, independent of a (bogus) video mime
        assertTrue(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_PDF, "a.pdf", "application/pdf"))
        assertFalse(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_PDF, "a.txt"))
        assertFalse(MediaFileClassifier.matchesLibraryType(MediaTypes.TYPE_PDF, "a.pdf", "video/mp4"))
    }

    @Test fun mediaLibraryTypeOfPdfAndPrecedence() {
        assertEquals(MediaTypes.TYPE_PDF, MediaFileClassifier.mediaLibraryTypeOf("a.pdf", ""))
        assertEquals(MediaTypes.TYPE_PDF, MediaFileClassifier.mediaLibraryTypeOf("a.PDF", "application/pdf"))
        // Video MIME still wins over extension, matching prior behaviour for other types
        assertEquals(MediaTypes.TYPE_VIDEO, MediaFileClassifier.mediaLibraryTypeOf("a.pdf", "video/mp4"))
        assertEquals(MediaTypes.TYPE_NOVEL, MediaFileClassifier.mediaLibraryTypeOf("a.txt", ""))
        assertEquals(MediaTypes.TYPE_MANGA, MediaFileClassifier.mediaLibraryTypeOf("a.cbz", ""))
        assertEquals(MediaTypes.TYPE_VIDEO, MediaFileClassifier.mediaLibraryTypeOf("a.mp4", ""))
        assertNull(MediaFileClassifier.mediaLibraryTypeOf("a.bin", ""))
    }

    @Test fun unknownTypeNeverMatches() {
        assertFalse(MediaFileClassifier.matchesLibraryType("unknown", "a.pdf"))
        assertFalse(MediaFileClassifier.matchesLibraryType("", "a.pdf"))
    }
}
