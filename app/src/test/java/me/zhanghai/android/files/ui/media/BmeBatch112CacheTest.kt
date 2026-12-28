package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.reader.MangaBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch112CacheTest {

    @Test fun coverFingerprintKeys() {
        val key = "f:/sdcard/a.zip"
        assertEquals("manga|f:/sdcard/a.zip", CoverCacheKeys.autoKey(key, "manga", ""))
        assertEquals("manga|f:/sdcard/a.zip|f1:100:2000", CoverCacheKeys.autoKey(key, "manga", CoverCacheKeys.fingerprint(100L, 2000L))) // Batch132 fingerprint prefix
        assertEquals("manga|f:/sdcard/a.zip|f1:100:3000", CoverCacheKeys.autoKey(key, "manga", CoverCacheKeys.fingerprint(100L, 3000L))) // Batch132 fingerprint prefix (CI #235 sync)
        assertFalse(CoverCacheKeys.autoKey(key, "manga", CoverCacheKeys.fingerprint(100L, 2000L)) == CoverCacheKeys.autoKey(key, "manga", CoverCacheKeys.fingerprint(100L, 3000L)))
        assertEquals("f1:-1:-1", CoverCacheKeys.fingerprint(-5L, -9L)) // Batch132 fingerprint prefix
        assertEquals("f1:0:0", CoverCacheKeys.fingerprint(0L, 0L)) // Batch132 fingerprint prefix (CI #235 sync)
        assertEquals(listOf("manga|f:/sdcard/a.zip"), CoverCacheKeys.keysToInvalidateOnRefresh(key, "manga"))
    }

    @Test fun mangaFingerprintAndOrphan() {
        assertEquals("100:2000", MangaBooks.extractFingerprint(100L, 2000L))
        assertFalse(MangaBooks.extractFingerprint(100L, 2000L) == MangaBooks.extractFingerprint(100L, 3000L))
        assertTrue(MangaBooks.localSourceMissing("f:/sdcard/gone.rar") { false })
        assertFalse(MangaBooks.localSourceMissing("f:/sdcard/here.rar") { true })
        assertFalse(MangaBooks.localSourceMissing("v:node-1") { false })
        assertFalse(MangaBooks.localSourceMissing(null) { false })
        assertFalse(MangaBooks.localSourceMissing("") { false })
    }
}
