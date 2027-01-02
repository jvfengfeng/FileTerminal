package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch78SearchFilterTest {

    private fun entries(): List<SearchFilter.Entry> = listOf(
        SearchFilter.Entry("docs", "", 0L, 1000L, true),
        SearchFilter.Entry("a.jpg", "JPG", 2000L, 2000L, false),
        SearchFilter.Entry("b.mp4", "mp4", 5000L, 3000L, false),
        SearchFilter.Entry("c.txt", "txt", 100L, 1500L, false),
        SearchFilter.Entry("d.zip", "zip", 10000L, 2500L, false),
        SearchFilter.Entry("e.bin", "bin", 500L, 2000L, false)
    )

    private fun namesOf(filter: SearchFilter.Filter): List<String> =
        SearchFilter.applyTo(entries(), filter).map { it.name }

    @Test fun emptyFilterKeepsAll() {
        val all = entries()
        assertEquals(6, namesOf(SearchFilter.Filter()).size)
        assertTrue(SearchFilter.Filter().isEmpty)
        assertEquals("", SearchFilter.summaryLine(SearchFilter.Filter()))
        assertEquals("共 6 项", SearchFilter.countLine(6, 6, SearchFilter.Filter()))
        assertEquals(all, SearchFilter.applyTo(all, SearchFilter.cleared()))
    }

    @Test fun kindFilters() {
        assertEquals(listOf("a.jpg"), namesOf(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertEquals(listOf("docs"), namesOf(SearchFilter.Filter(kind = SearchFilter.Kind.DIRECTORY)))
        assertEquals(listOf("a.jpg", "b.mp4", "c.txt", "d.zip", "e.bin"), namesOf(SearchFilter.Filter(kind = SearchFilter.Kind.FILE)))
        assertEquals(listOf("e.bin"), namesOf(SearchFilter.Filter(kind = SearchFilter.Kind.OTHER)))
        assertEquals("符合 1 / 共 6 项", SearchFilter.countLine(1, 6, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
    }

    @Test fun combinedKindSizeTime() {
        val filter = SearchFilter.Filter(kind = SearchFilter.Kind.VIDEO, minBytes = 4000L, maxBytes = 6000L, fromMs = 2500L, toMs = 3500L)
        assertEquals(listOf("b.mp4"), namesOf(filter))
        assertFalse(SearchFilter.matchesExt(true, "", 0L, 3000L, filter))
        assertFalse(SearchFilter.matchesExt(false, "mp4", 3999L, 3000L, filter))
        assertTrue(SearchFilter.matchesExt(false, ".MP4", 4000L, 2500L, filter))
    }

    @Test fun boundariesInclusiveAndNormalization() {
        assertEquals(listOf("c.txt", "e.bin"), namesOf(SearchFilter.Filter(minBytes = 0L, maxBytes = 1000L)))
        assertEquals(listOf("a.jpg", "e.bin"), namesOf(SearchFilter.Filter(fromMs = 2000L, toMs = 2000L)))
        assertEquals(listOf("a.jpg", "b.mp4"), namesOf(SearchFilter.Filter(minBytes = 6000L, maxBytes = 1000L)))
        assertEquals(listOf("c.txt", "e.bin"), namesOf(SearchFilter.Filter(minBytes = -50L, maxBytes = 600L)))
        assertEquals(listOf("a.jpg", "b.mp4", "c.txt", "d.zip", "e.bin"), namesOf(SearchFilter.Filter(fromMs = 3000L, toMs = 1500L)))
    }

    @Test fun extNormalizationAndSummary() {
        assertEquals(SearchFilter.Kind.IMAGE, SearchFilter.kindOfExt(".JPG"))
        assertEquals(SearchFilter.Kind.IMAGE, SearchFilter.kindOfExt(" jpg "))
        assertEquals(SearchFilter.Kind.OTHER, SearchFilter.kindOfExt(null))
        assertEquals(SearchFilter.Kind.OTHER, SearchFilter.kindOfExt(""))
        assertEquals("图片", SearchFilter.summaryLine(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertEquals("大小 1000 B–2.0 KB", SearchFilter.summaryLine(SearchFilter.Filter(minBytes = 1000L, maxBytes = 2000L)))
        assertTrue(SearchFilter.cleared().isEmpty)
    }
}