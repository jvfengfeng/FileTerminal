package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** 第326批 保险箱媒体库 ZIP 漫画仍打不开复修纯逻辑单测（手工复算）。 */
class BmeBatch326VaultZipMangaTest {

    @Test fun dirContainsLivePlainTempGuardsWholeDirEviction() {
        val livePath = "/tmp/manga/varc_3_abc/decrypted_1.tmp"
        val live = setOf(livePath)
        assertTrue(MangaBooks.dirContainsLivePlainTemp(listOf("/tmp/manga/varc_3_abc/archive.zip.enc", livePath), live))
        assertFalse(MangaBooks.dirContainsLivePlainTemp(listOf("/tmp/manga/varc_3_abc/archive.zip.enc"), live))
        assertFalse(MangaBooks.dirContainsLivePlainTemp(emptyList(), live))
        assertFalse(MangaBooks.dirContainsLivePlainTemp(listOf(livePath), emptySet()))
    }

    @Test fun pageReadFailureDetailSurfacesTypeWhenMessageEmpty() {
        assertEquals("IOException", MangaBooks.pageReadFailureDetail(java.io.IOException()))
        assertEquals("ZipException", MangaBooks.pageReadFailureDetail(java.util.zip.ZipException()))
        assertEquals("IOException", MangaBooks.pageReadFailureDetail(null))
        assertEquals("bad header", MangaBooks.pageReadFailureDetail(java.io.IOException("bad header")))
        assertEquals("a".repeat(60), MangaBooks.pageReadFailureDetail(java.io.IOException("a".repeat(80))))
    }

    @Test fun constructedZipPageListCoversNestedUpperCaseAndChineseNames() {
        val tmp = File.createTempFile("batch326", ".zip")
        try {
            ZipOutputStream(tmp.outputStream()).use { zos ->
                fun add(name: String, data: ByteArray) {
                    val e = ZipEntry(name)
                    zos.putNextEntry(e)
                    zos.write(data)
                    zos.closeEntry()
                }
                add("第1话/001.JPG", ByteArray(64) { 1 })
                add("第1话/002.png", ByteArray(32) { 2 })
                add("__MACOSX/._001.JPG", byteArrayOf(9, 9, 9))
                add("folder/003.webp", ByteArray(16) { 3 })
            }
            ZipFile(tmp).use { zip ->
                val names = ArrayList<String>()
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && MangaBooks.isMangaPageEntryName(entry.name) && entry.size > 0L) {
                        names.add(entry.name)
                    }
                }
                assertEquals(3, names.size)
                assertTrue(names.contains("第1话/001.JPG"))
                assertTrue(names.contains("第1话/002.png"))
                assertTrue(names.contains("folder/003.webp"))
                val first = zip.getInputStream(zip.getEntry("第1话/001.JPG")).use { it.readBytes() }
                assertEquals(64, first.size)
                assertEquals(1.toByte(), first[0])
            }
        } finally { tmp.delete() }
    }

    @Test fun extensionlessAndUpperCaseImageEntriesBoundary() {
        assertFalse(MangaBooks.isMangaPageEntryName("folder/noext"))
        assertTrue(MangaBooks.isMangaPageEntryName("folder/a.JPG"))
        assertTrue(MangaBooks.isMangaPageEntryName("folder/a.JpEg"))
        assertFalse(MangaBooks.isMangaPageEntryName("folder/a.txt"))
    }
}
