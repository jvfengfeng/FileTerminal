package me.zhanghai.android.files.vault

import me.zhanghai.android.files.reader.ChapterFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch68Test {

    private fun e(id: String, parent: String?, name: String, dir: Boolean = false, size: Long = 0L, trash: Boolean = false) =
        VaultSpaceAnalysis.Entry(id, parent, name, dir, size, trash)

    @Test fun emptyVault() {
        val r = VaultSpaceAnalysis.analyze(emptyList())
        assertEquals(0L, r.totalBytes)
        assertEquals(0L, r.activeBytes)
        assertEquals(0L, r.trashBytes)
        assertEquals(0, r.fileCount)
        assertEquals(0, r.folderCount)
        assertEquals(0, r.trashFileCount)
        assertTrue(r.largest.isEmpty())
        assertEquals(VaultSpaceAnalysis.Kind.values().size, r.byKind.size)
        assertTrue(r.byKind.all { it.count == 0 && it.bytes == 0L })
    }

    @Test fun kindClassification() {
        assertEquals(VaultSpaceAnalysis.Kind.VIDEO, VaultSpaceAnalysis.kindOf("a.mp4", false))
        assertEquals(VaultSpaceAnalysis.Kind.MANGA, VaultSpaceAnalysis.kindOf("a.cbz", false))
        assertEquals(VaultSpaceAnalysis.Kind.MANGA, VaultSpaceAnalysis.kindOf("a.zip", false))
        assertEquals(VaultSpaceAnalysis.Kind.NOVEL, VaultSpaceAnalysis.kindOf("a.epub", false))
        assertEquals(VaultSpaceAnalysis.Kind.NOVEL, VaultSpaceAnalysis.kindOf("a.txt", false))
        assertEquals(VaultSpaceAnalysis.Kind.PDF, VaultSpaceAnalysis.kindOf("a.pdf", false))
        assertEquals(VaultSpaceAnalysis.Kind.IMAGE, VaultSpaceAnalysis.kindOf("a.jpg", false))
        assertEquals(VaultSpaceAnalysis.Kind.OTHER, VaultSpaceAnalysis.kindOf("a.bin", false))
        assertEquals(VaultSpaceAnalysis.Kind.OTHER, VaultSpaceAnalysis.kindOf("folder", true))
        // 大小写扩展名不敏感（MediaFileClassifier.extensionOf 小写化口径）
        assertEquals(VaultSpaceAnalysis.Kind.VIDEO, VaultSpaceAnalysis.kindOf("A.MP4", false))
    }

    @Test fun aggregateTopAndTrashSeparate() {
        val entries = listOf(
            e("d1", null, "视频夹", dir = true),
            e("v1", "d1", "big.mp4", size = 500L),
            e("v2", "d1", "small.mp4", size = 100L),
            e("n1", null, "book.epub", size = 300L),
            e("p1", null, "doc.pdf", size = 200L),
            e("i1", null, "pic.jpg", size = 50L),
            e("o1", null, "data.bin", size = 10L),
            e("t1", VaultTrash.TRASH_ROOT_ID, "trashed-big.mp4", size = 9999L, trash = true),
            e("t2", "t1", "inner.txt", size = 111L, trash = true)
        )
        val r = VaultSpaceAnalysis.analyze(entries)
        assertEquals(6, r.fileCount) // 活跃文件：视频2 + 小说/PDF/图片/其它各1；回收站2个单列在 trashFileCount
        assertEquals(1, r.folderCount)
        assertEquals(2, r.trashFileCount)
        assertEquals(1160L, r.activeBytes)
        assertEquals(10110L, r.trashBytes)
        assertEquals(11270L, r.totalBytes)
        val video = r.byKind.first { it.kind == VaultSpaceAnalysis.Kind.VIDEO }
        assertEquals(2, video.count)
        assertEquals(600L, video.bytes)
        // 回收站文件不进类型统计与最大列表
        assertEquals(1, r.byKind.first { it.kind == VaultSpaceAnalysis.Kind.NOVEL }.count)
        assertEquals("big.mp4", r.largest[0].name)
        assertTrue(r.largest.none { it.inTrash })
    }

    @Test fun largestTieBreakAndTopN() {
        val entries = listOf(
            e("a", null, "b.txt", size = 100L),
            e("b", null, "A.txt", size = 100L),
            e("c", null, "c.txt", size = 100L),
            e("d", null, "z.txt", size = 50L)
        )
        val r = VaultSpaceAnalysis.analyze(entries, topN = 2)
        assertEquals(2, r.largest.size)
        // 同大小按名称（小写）升序
        assertEquals(listOf("A.txt", "b.txt"), r.largest.map { it.name })
        val all = VaultSpaceAnalysis.analyze(entries)
        assertEquals(4, all.largest.size)
        assertEquals("z.txt", all.largest.last().name)
    }

    @Test fun catalogFilterCases() {
        val titles = listOf("第一章 起始", "第二章 风波", "Chapter 3", "第三章 起始之夜")
        // 空关键词不过滤（清空恢复全目录）
        assertEquals(listOf(0, 1, 2, 3), ChapterFilter.filteredIndices(titles, ""))
        assertEquals(listOf(0, 1, 2, 3), ChapterFilter.filteredIndices(titles, "   "))
        // 大小写不敏感
        assertEquals(listOf(2), ChapterFilter.filteredIndices(titles, "CHAPTER"))
        assertTrue(ChapterFilter.matches("Chapter 3", "chapter"))
        // 无结果
        assertTrue(ChapterFilter.filteredIndices(titles, "不存在").isEmpty())
        assertFalse(ChapterFilter.matches("第二章 风波", "不存在"))
        // 标题命中保持顺序
        assertEquals(listOf(0, 3), ChapterFilter.filteredIndices(titles, "起始"))
    }

    @Test fun entryOfAndSummary() {
        val node = VaultNode("x", "p", "a.mp4", false, 42L, 0L, null)
        val entry = VaultSpaceAnalysis.entryOf(node, false)
        assertEquals("x", entry.id)
        assertEquals("p", entry.parentId)
        assertEquals(42L, entry.size)
        val neg = VaultSpaceAnalysis.entryOf(VaultNode("y", null, "b.bin", false, -5L, 0L, null), true)
        assertEquals(0L, neg.size)
        val r = VaultSpaceAnalysis.analyze(listOf(entry))
        assertEquals("共 1 个文件 · 0 个文件夹 · 回收站 0 个文件", VaultSpaceAnalysis.summaryLine(r))
        assertEquals("视频：1 个", VaultSpaceAnalysis.kindLine(r.byKind.first { it.kind == VaultSpaceAnalysis.Kind.VIDEO }))
        // 父路径标签
        val parent = e("p", null, "视频夹", dir = true)
        assertEquals("根目录", VaultSpaceAnalysis.parentLabel(e("z", null, "a.mp4", size = 1L)) { emptyList() })
        assertEquals("视频夹", VaultSpaceAnalysis.parentLabel(entry) { id -> if (id == "p") listOf(parent) else emptyList() })
    }
}