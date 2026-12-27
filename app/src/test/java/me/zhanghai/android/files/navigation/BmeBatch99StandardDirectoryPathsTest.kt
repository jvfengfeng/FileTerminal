package me.zhanghai.android.files.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch99StandardDirectoryPathsTest {

    @Test fun parseSkipsMalformedLines() {
        val m = StandardDirectoryPaths.parse("DCIM\t/sdcard/DCIM\n\nNoTabLine\n\t/no-key\nDCIM\t\nDCIM\t/sdcard/DCIM2\nDownload\t/sdcard/Download\nNoTab\nA\t/b")
        assertEquals(listOf("/sdcard/DCIM", "/sdcard/DCIM2"), m["DCIM"])
        assertEquals(listOf("/sdcard/Download"), m["Download"])
        assertEquals(listOf("/b"), m["A"])
        assertEquals(3, m.size)
        assertEquals(listOf("DCIM", "Download", "A"), m.keys.toList())
    }

    @Test fun parseTrimsPath() {
        val m = StandardDirectoryPaths.parse("K\t/sdcard/x   \nK\t  /sdcard/y")
        assertEquals(listOf("/sdcard/x", "/sdcard/y"), m["K"])
    }

    @Test fun formatRoundTrip() {
        val src = linkedMapOf<String, List<String>>("B" to listOf("/b1", "/b2"), "A" to listOf("/a1"), "E" to emptyList())
        val text = StandardDirectoryPaths.format(src)
        assertEquals("B\t/b1\nB\t/b2\nA\t/a1", text)
        val back = StandardDirectoryPaths.parse(text)
        assertEquals(listOf("/b1", "/b2"), back["B"])
        assertEquals(listOf("/a1"), back["A"])
        assertEquals(2, back.size)
        assertEquals("", StandardDirectoryPaths.format(emptyMap()))
        assertTrue(StandardDirectoryPaths.parse("").isEmpty())
    }

    @Test fun parseBlankAndOnlyBadLinesEmpty() {
        assertTrue(StandardDirectoryPaths.parse("").isEmpty())
        assertTrue(StandardDirectoryPaths.parse("\n\n").isEmpty())
        assertTrue(StandardDirectoryPaths.parse("no-tab").isEmpty())
        assertTrue(StandardDirectoryPaths.parse("\tonlytab").isEmpty())
        assertTrue(StandardDirectoryPaths.parse("K\t").isEmpty())
    }
}
