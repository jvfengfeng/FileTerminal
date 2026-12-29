package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第221批：缓存清理与占用分析边界纯逻辑单测（断言手工复算）。
// 符号链接不跟随：scanDirFull 对根链接与子链接均不计量不下钻；饱和累加：畸形大值钳上限不回绕负数；
// 文件数合计饱和到 Int 最大值；大文件与类型清理选中与组总大小饱和；常规小值口径逐值不变。纯逻辑加临时目录 IO，无 Robolectric。
class BmeBatch221CacheUsageBoundaryTest {

    private fun cand(path: String, size: Long) =
        LargeFileCleaner.Candidate(path, path.substringAfterLast('/'), size, 0L)

    @Test fun scanDirDoesNotFollowSymlinks() {
        // 手工复算：根下实文件 a 100 字节 + 子目录实文件 b 23 字节 = 123 字节 2 文件；
        // 链向实文件的链接与链向子目录的链接均不计量不下钻（链若被跟随会多计 100 与 23 并可能成环）
        val dir = java.io.File.createTempFile("cache221", "").let { f -> f.delete(); f.mkdirs(); f }
        val outside = java.io.File.createTempFile("cache221out", "").let { f -> f.delete(); f.mkdirs(); f }
        try {
            java.io.File(dir, "a.bin").writeBytes(ByteArray(100))
            val sub = java.io.File(dir, "sub"); sub.mkdirs()
            java.io.File(sub, "b.bin").writeBytes(ByteArray(23))
            java.io.File(outside, "c.bin").writeBytes(ByteArray(7))
            val fileLink = java.io.File(dir, "linkfile.bin")
            val dirLink = java.io.File(dir, "linkdir")
            java.nio.file.Files.createSymbolicLink(fileLink.toPath(), java.io.File(sub, "b.bin").toPath())
            java.nio.file.Files.createSymbolicLink(dirLink.toPath(), outside.toPath())
            val scan = CacheUsage.scanDirFull(dir)
            assertEquals(123L, scan.bytes)
            assertEquals(2, scan.fileCount)
            assertFalse(scan.truncated)
            assertEquals(123L to 2, CacheUsage.scanDir(dir))
            // 根本身为链接时不跟随：按 0 计
            assertEquals(CacheUsage.DirScan(0L, 0, false), CacheUsage.scanDirFull(dirLink))
            // 链接判定与实文件对照
            assertTrue(CacheUsage.isSymbolicLink(fileLink))
            assertFalse(CacheUsage.isSymbolicLink(java.io.File(dir, "a.bin")))
        } finally { dir.deleteRecursively(); outside.deleteRecursively() }
    }

    @Test fun cacheTotalsSaturate() {
        // 手工复算：两条各 MAX 的字节饱和到 MAX 不回绕；文件数两条各 Int 最大值饱和到 Int 最大值
        val stats = listOf(
            CacheUsage.Stat(CacheUsage.Category.MANGA, Long.MAX_VALUE, Int.MAX_VALUE),
            CacheUsage.Stat(CacheUsage.Category.OTHER, Long.MAX_VALUE, Int.MAX_VALUE)
        )
        assertEquals(Long.MAX_VALUE, CacheUsage.totalBytes(stats))
        assertEquals(Int.MAX_VALUE, CacheUsage.totalFiles(stats))
        // 常规小值回归：100 加 23 字节、2 加 3 文件逐值不变；负字节与负文件数按 0
        val small = listOf(
            CacheUsage.Stat(CacheUsage.Category.MANGA, 100L, 2),
            CacheUsage.Stat(CacheUsage.Category.OTHER, 23L, 3),
            CacheUsage.Stat(CacheUsage.Category.OPEN_CACHE, -1L, -1)
        )
        assertEquals(123L, CacheUsage.totalBytes(small))
        assertEquals(5, CacheUsage.totalFiles(small))
    }

    @Test fun cleanerTotalsSaturate() {
        // 手工复算：两项各 MAX 选中饱和到 MAX 不回绕负数；大文件口与类型口同值；组总大小同饱和
        val big = listOf(cand("/x/a.bin", Long.MAX_VALUE), cand("/x/b.bin", Long.MAX_VALUE), cand("/x/c.bin", 5L))
        val sel = setOf("/x/a.bin", "/x/b.bin")
        assertEquals(Long.MAX_VALUE, LargeFileCleaner.selectedTotal(big, sel))
        assertEquals(Long.MAX_VALUE, TypedCleaner.selectedTotal(big, sel))
        // 未选第三项不计入；全选仍饱和到 MAX
        assertEquals(5L, LargeFileCleaner.selectedTotal(big, setOf("/x/c.bin")))
        assertEquals(Long.MAX_VALUE, LargeFileCleaner.selectedTotal(big, setOf("/x/a.bin", "/x/b.bin", "/x/c.bin")))
        val group = TypedCleaner.Group(TypedCleaner.Category.LARGE_FILE, big)
        assertEquals(Long.MAX_VALUE, group.totalBytes)
        assertEquals(3, group.count)
        // 常规小值回归：100 加 23 逐值不变（饱和助手不改小值口径）
        val small = listOf(cand("/y/a.bin", 100L), cand("/y/b.bin", 23L))
        assertEquals(123L, LargeFileCleaner.saturatingTotal(small.map { it.size }))
        assertEquals(123L, LargeFileCleaner.selectedTotal(small, setOf("/y/a.bin", "/y/b.bin")))
    }
}
