package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultSpaceAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第141批：占用分析统计口径纯逻辑单测（断言手工复算）。
 *  字节饱和累加、百分比舍入合计口径、保险箱空间合计饱和。纯逻辑无需 Robolectric。 */
class BmeBatch141UsageBoundaryTest {

    @Test fun saturatingAddNeverWraps() {
        // 手工复算：负数按 0；恰满不触发饱和；超 1 钳到 Long.MAX_VALUE=9223372036854775807
        assertEquals(0L, CacheUsage.saturatingAdd(0L, 0L))
        assertEquals(5L, CacheUsage.saturatingAdd(-3L, 5L))
        assertEquals(5L, CacheUsage.saturatingAdd(5L, -3L))
        assertEquals(9223372036854775807L, CacheUsage.saturatingAdd(Long.MAX_VALUE, 0L))
        assertEquals(9223372036854775807L, CacheUsage.saturatingAdd(Long.MAX_VALUE, 1L))
        assertEquals(9223372036854775807L, CacheUsage.saturatingAdd(Long.MAX_VALUE - 1L, 2L))
        assertEquals(Long.MAX_VALUE - 1L, CacheUsage.saturatingAdd(Long.MAX_VALUE - 1L, 0L))
        // totalBytes 折叠饱和：两条各 MAX/2+1 的 Stat 合计钳 MAX 不回绕负数
        val stats = listOf(
            CacheUsage.Stat(CacheUsage.Category.MANGA, Long.MAX_VALUE - 1L, 1),
            CacheUsage.Stat(CacheUsage.Category.OTHER, 10L, 1)
        )
        assertEquals(Long.MAX_VALUE, CacheUsage.totalBytes(stats))
    }

    @Test fun percentRoundingSumMayDiffer() {
        // 每项 %.1f 独立四舍五入：三项各 1/3 -> 33.3%*3 合计 99.9（预期舍入差，非 bug）
        assertEquals("33.3%", FolderUsage.percentText(1L, 3L))
        assertEquals("66.7%", FolderUsage.percentText(2L, 3L))
        assertEquals("100.0%", FolderUsage.percentText(3L, 3L))
        assertEquals("百分比为各项独立计算，合计可能因四舍五入略有偏差", FolderUsage.percentNote())
    }

    private fun ve(id: String, size: Long, trash: Boolean = false) =
        VaultSpaceAnalysis.Entry(id, null, id + ".mp4", false, size, trash)

    @Test fun vaultSpaceSaturates() {
        // 两条各 Long.MAX_VALUE 的活跃文件：total/active 钳 MAX 不回绕；byKind 视频同钳
        val r = VaultSpaceAnalysis.analyze(listOf(ve("a", Long.MAX_VALUE), ve("b", Long.MAX_VALUE)))
        assertEquals(Long.MAX_VALUE, r.totalBytes)
        assertEquals(Long.MAX_VALUE, r.activeBytes)
        assertEquals(Long.MAX_VALUE, r.byKind.first { it.kind == VaultSpaceAnalysis.Kind.VIDEO }.bytes)
        assertEquals(2, r.fileCount)
        // 回收站单列同样饱和，合计 total 仍钳 MAX
        val r2 = VaultSpaceAnalysis.analyze(listOf(ve("a", Long.MAX_VALUE), ve("t", Long.MAX_VALUE, trash = true)))
        assertEquals(Long.MAX_VALUE, r2.trashBytes)
        assertEquals(Long.MAX_VALUE, r2.totalBytes)
        assertTrue(r2.largest.none { it.inTrash })
    }
}
