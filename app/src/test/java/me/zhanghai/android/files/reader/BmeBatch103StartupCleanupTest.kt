package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BmeBatch103StartupCleanupTest {

    private fun dir(name: String): File = object : File(name) {
        override fun isDirectory(): Boolean = true
    }

    private fun plain(name: String): File = File(name)

    @Test fun staleSelectionPicksVaultDirsOnly() {
        val pick = MangaBooks.staleVaultDirs(listOf(
            dir("varc_3_abc123"),
            dir("x_v_7_deadbeef"),
            dir("x_l_9_localhash"),
            plain("varc_99_file"),
            plain("readme.txt")
        ))
        assertEquals(2, pick.staleDirs.size)
        assertEquals(listOf("varc_3_abc123", "x_v_7_deadbeef"), pick.staleDirs.map { it.name })
        assertEquals(99, pick.maxGen)
    }

    @Test fun staleSelectionEmptyAndLocalOnly() {
        val empty = MangaBooks.staleVaultDirs(emptyList())
        assertTrue(empty.staleDirs.isEmpty())
        val local = MangaBooks.staleVaultDirs(listOf(dir("x_l_5_hash")))
        assertTrue(local.staleDirs.isEmpty())
        val bad = MangaBooks.staleVaultDirs(listOf(dir("varc_x_hash")))
        assertEquals(1, bad.staleDirs.size)
        assertTrue(bad.staleDirs[0].name == "varc_x_hash")
    }

    @Test fun staleSelectionMaxGenFromEntriesOnly() {
        // 纯函数不读全局代次：同一输入两次结果一致，maxGen 只由条目决定（varc_1 -> 1）
        val a = MangaBooks.staleVaultDirs(listOf(dir("varc_1_a")))
        val b = MangaBooks.staleVaultDirs(listOf(dir("varc_1_a")))
        assertEquals(1, a.maxGen)
        assertEquals(a.maxGen, b.maxGen)
        assertEquals(1, a.staleDirs.size)
        assertEquals(1, b.staleDirs.size)
        // 无保险箱条目时 maxGen 为 0（不抬升）
        assertEquals(0, MangaBooks.staleVaultDirs(listOf(dir("x_l_5_hash"))).maxGen)
    }
}
