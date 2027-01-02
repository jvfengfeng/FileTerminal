package me.zhanghai.android.files.reader

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 第467批：真实 ZIP 文件走完生产列页与读页链路的端到端单测（Robolectric JVM）。
 *  本地路径经 MangaBooks.open -> ZipFileMangaBook（真实 ZipFile、页列表、ioLock 串行读页）；
 *  保险箱 v: 路径需 VaultManager 密文加代次缓存，属仪器化层（见 build.md 第467批未覆盖项）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch467RealZipMangaE2eTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun writeZip(entries: List<Pair<String, ByteArray>>): File {
        val tmp = File.createTempFile("batch467", ".zip")
        ZipOutputStream(tmp.outputStream()).use { zos ->
            entries.forEach { (name, data) ->
                zos.putNextEntry(ZipEntry(name))
                if (data.isNotEmpty()) zos.write(data)
                zos.closeEntry()
            }
        }
        return tmp
    }

    private fun pageMarker(fill: Int, len: Int): ByteArray = ByteArray(len) { fill.toByte() }

    @Test fun realZipNestedUpperCaseAndForksListAndReadPages() {
        val zip = writeZip(listOf(
            "第1话/10.JPG" to pageMarker(10, 40),
            "第1话/2.png" to pageMarker(2, 24),
            "第1话/1.Png" to pageMarker(1, 12),
            "__MACOSX/._2.png" to pageMarker(9, 8),
            "__MACOSX/2.png" to pageMarker(9, 8),
            "folder/._3.jpg" to pageMarker(9, 8),
            "readme.txt" to pageMarker(9, 8),
            "empty/zero.jpg" to ByteArray(0)
        ))
        try {
            MangaBooks.open(context, "f:" + zip.absolutePath, zip.name).use { book ->
                assertEquals(zip.name.substringBeforeLast('.'), book.title)
                // 手工复算：资源叉两条、._ 一条、txt 与零字节各一条被排除，只剩三页；自然序 1 < 2 < 10
                assertEquals(3, book.pageCount)
                assertArrayEquals(pageMarker(1, 12), book.pageBytes(0))
                assertArrayEquals(pageMarker(2, 24), book.pageBytes(1))
                assertArrayEquals(pageMarker(10, 40), book.pageBytes(2))
            }
        } finally { zip.delete() }
    }

    @Test fun realZipNoUsablePagesSurfacesMessageAndType() {
        val zip = writeZip(listOf(
            "__MACOSX/._a.jpg" to pageMarker(9, 8),
            "notes.txt" to pageMarker(9, 8),
            "zero.png" to ByteArray(0)
        ))
        try {
            try {
                MangaBooks.open(context, "f:" + zip.absolutePath, zip.name)
                fail("应抛 IOException")
            } catch (e: IOException) {
                val detail = MangaBooks.pageReadFailureDetail(e)
                assertTrue(detail.isNotBlank())
                assertTrue(e.message!!.contains("没有") || detail.contains("没有"))
            }
        } finally { zip.delete() }
    }

    @Test fun realZipConcurrentPageReadsDoNotCrossOrThrow() {
        val expected = (0 until 12).map { pageMarker(100 + it, 300) }
        val entries = (0 until 12).map { idx -> "p" + idx.toString().padStart(2, '0') + ".jpg" to expected[idx] }
        val zip = writeZip(entries)
        try {
            MangaBooks.open(context, "f:" + zip.absolutePath, zip.name).use { book ->
                assertEquals(12, book.pageCount)
                val results = Collections.synchronizedMap(HashMap<Int, ByteArray>())
                val errors = Collections.synchronizedList(ArrayList<Throwable>())
                val pool = Executors.newFixedThreadPool(6)
                val done = CountDownLatch(12)
                try {
                    (0 until 12).forEach { idx ->
                        pool.execute {
                            try { results[idx] = book.pageBytes(idx) } catch (t: Throwable) { errors.add(t) } finally { done.countDown() }
                        }
                    }
                    assertTrue(done.await(30, TimeUnit.SECONDS))
                } finally { pool.shutdownNow() }
                assertTrue("并发读页不应抛错: " + errors.firstOrNull(), errors.isEmpty())
                (0 until 12).forEach { idx -> assertArrayEquals(expected[idx], results[idx]) }
            }
        } finally { zip.delete() }
    }

    @Test fun realZipCorruptSurfacesDamageCategoryNotGeneric() {
        val tmp = File.createTempFile("batch467bad", ".zip")
        tmp.writeBytes(byteArrayOf(80, 75, 3, 4, 1, 2, 3))
        try {
            try {
                MangaBooks.open(context, "f:" + tmp.absolutePath, tmp.name)
                fail("损坏归档应抛 IOException")
            } catch (e: IOException) {
                val msg = e.message.orEmpty()
                // CI #682 复现口径：构造期 ZipException 已由生产包装成归档损坏类别，断言必须同时满足类别词与原异常类名透出，防恒真放宽
                assertTrue("损坏类别应透出: " + msg, msg.contains("归档损坏") || msg.contains("无法读取"))
                assertTrue("应保留 ZIP 细节头: " + msg, msg.contains("zip END header") || msg.contains("ZipException") || msg.contains("损坏"))
                val causeName = e.cause?.javaClass?.simpleName.orEmpty()
                assertTrue("原异常类名应入 cause 链: " + causeName, causeName.contains("Zip") || causeName.contains("EOF"))
            }
        } finally { tmp.delete() }
    }
}
