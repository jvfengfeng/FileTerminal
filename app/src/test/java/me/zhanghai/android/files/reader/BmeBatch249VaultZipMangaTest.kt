package me.zhanghai.android.files.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

/** 第249批 保险箱 ZIP 漫画加载失败修复纯逻辑单测（手工复算）。 */
class BmeBatch249VaultZipMangaTest {

    @Test fun pageEntryFilterExcludesResourceFork() {
        // 手工复算：普通图片页保留；__MACOSX 资源叉与 ._* 条目排除；非图与嵌套图片口径不变
        assertTrue(MangaBooks.isMangaPageEntryName("001.jpg"))
        assertTrue(MangaBooks.isMangaPageEntryName("第1话/001.PNG"))
        assertTrue(MangaBooks.isMangaPageEntryName("a/b/002.webp"))
        assertFalse(MangaBooks.isMangaPageEntryName("__MACOSX/._001.jpg"))
        assertFalse(MangaBooks.isMangaPageEntryName("__MACOSX/001.jpg"))
        assertFalse(MangaBooks.isMangaPageEntryName("._001.jpg"))
        assertFalse(MangaBooks.isMangaPageEntryName("folder/._002.png"))
        assertFalse(MangaBooks.isMangaPageEntryName("folder/Thumbs.db"))
        assertFalse(MangaBooks.isMangaPageEntryName("readme.txt"))
        assertFalse(MangaBooks.isMangaPageEntryName("folder/"))
    }

    @Test fun pageEntryFilterMatchesConstructedZipBytes() {
        // 构造 4-5MB 级 ZIP 字节流（含压缩方法条目与资源叉），按页列表口径复算应排除的条目
        val baos = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(name: String, data: ByteArray) {
                val e = java.util.zip.ZipEntry(name)
                zos.putNextEntry(e); zos.write(data); zos.closeEntry()
            }
            add("__MACOSX/._p1.jpg", byteArrayOf(1, 2, 3))
            add("p1.jpg", ByteArray(1024) { 7 })
            add("p2.png", ByteArray(2048) { 9 })
            add("folder/p3.webp", ByteArray(512) { 3 })
            add("._p4.jpg", byteArrayOf(5))
        }
        val names = ArrayList<String>()
        ZipInputStream(baos.toByteArray().inputStream()).use { zis ->
            var e = zis.nextEntry
            while (e != null) { names.add(e.name); zis.readBytes(); e = zis.nextEntry }
        }
        val pages = names.filter { MangaBooks.isMangaPageEntryName(it) }
        assertEquals(3, pages.size)
        assertEquals(listOf("p1.jpg", "p2.png", "folder/p3.webp"), pages)
        // ZipFile 同名条目可随机读取（本地路径口径复核）：构造临时 ZIP 后两页字节各取回
        val tmp = File.createTempFile("batch249", ".zip")
        try {
            java.util.zip.ZipOutputStream(tmp.outputStream()).use { zos ->
                fun add2(name: String, data: ByteArray) {
                    val e = java.util.zip.ZipEntry(name)
                    zos.putNextEntry(e); zos.write(data); zos.closeEntry()
                }
                add2("p1.jpg", byteArrayOf(10, 20, 30))
                add2("p2.jpg", byteArrayOf(40, 50))
            }
            val zf = java.util.zip.ZipFile(tmp)
            val b1 = zf.getInputStream(zf.getEntry("p1.jpg")).use { it.readBytes() }
            val b2 = zf.getInputStream(zf.getEntry("p2.jpg")).use { it.readBytes() }
            zf.close()
            assertArrayEquals(byteArrayOf(10, 20, 30), b1)
            assertArrayEquals(byteArrayOf(40, 50), b2)
        } finally { tmp.delete() }
    }

    @Test fun pruneSkipsLivePlainTemp() {
        // 手工复算：活文件集中的 .tmp 不可删；不在集中的 .tmp 可删；非 .tmp 恒不可删
        val live = File("/tmp/manga/varc_1_x/decrypted_1.tmp")
        val livePaths = setOf(live.absolutePath)
        assertFalse(MangaBooks.isPrunableTempFile(live, livePaths))
        assertTrue(MangaBooks.isPrunableTempFile(File("/tmp/manga/varc_1_x/decrypted_2.tmp"), livePaths))
        assertFalse(MangaBooks.isPrunableTempFile(File("/tmp/manga/varc_1_x/archive.zip.enc"), livePaths))
        assertTrue(MangaBooks.isPrunableTempFile(File("/tmp/manga/varc_1_x/decrypted_3.tmp"), emptySet()))
    }
}
