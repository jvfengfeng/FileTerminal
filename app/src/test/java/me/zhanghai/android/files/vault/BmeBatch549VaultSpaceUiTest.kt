package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第549批：保险箱空间分析界面 UI 复查纯逻辑（手工核算）。
// 1) overviewContentDescription549：总占用整句含回收站口径+三计数（负钳零），与视觉两行同源。
// 2) kindRowContentDescription549：类型行「label：N 个（负钳零），<大小>」整句。
// 3) largestRowContentDescription549：最大文件行「名，大小，完整路径，点击定位」整句（空名未命名、空大小省略段、空路径根目录）。
// 既有口径回归：251 summaryLineWithoutTrash 去重、463 空态三分支、68 analyze/kindOf/parentLabel、141 饱和聚合。
class BmeBatch549VaultSpaceUiTest {

    private fun report549(files: Int, folders: Int, trash: Int) =
        VaultSpaceAnalysis.Report(11270L, 1160L, 10110L, files, folders, trash, emptyList(), emptyList())

    @Test fun overviewContentDescription549() {
        // 手工核算：总占用 <trim 后总文本>（明文，含回收站），共 N 个文件 · M 个文件夹，回收站 K 个文件
        assertEquals(
            "总占用 11.0 KB（明文，含回收站），共 6 个文件 · 1 个文件夹，回收站 2 个文件",
            VaultSpaceAnalysis.overviewContentDescription549(" 11.0 KB ", report549(6, 1, 2))
        )
        assertEquals(
            "总占用 0 B（明文，含回收站），共 0 个文件 · 0 个文件夹，回收站 0 个文件",
            VaultSpaceAnalysis.overviewContentDescription549("0 B", report549(0, 0, 0))
        )
        // 负计数钳零不报负数
        assertEquals(
            "总占用 1.0 KB（明文，含回收站），共 0 个文件 · 0 个文件夹，回收站 0 个文件",
            VaultSpaceAnalysis.overviewContentDescription549("1.0 KB", report549(-3, -1, -2))
        )
        // 与 251 同源计数：文件/文件夹数同值（251 视觉行去回收站段，549 整句保留供读屏对账）
        assertTrue(VaultSpaceAnalysis.overviewContentDescription549("11.0 KB", report549(6, 1, 2)).contains("共 6 个文件 · 1 个文件夹"))
        assertEquals("共 6 个文件 · 1 个文件夹", VaultSpaceAnalysis.summaryLineWithoutTrash(report549(6, 1, 2)))
    }

    @Test fun kindRowContentDescription549() {
        // 手工核算：label + ： + 计数（负钳零） + 个， + trim 后大小文本
        assertEquals("视频：3 个，1.9 MB", VaultSpaceAnalysis.kindRowContentDescription549(VaultSpaceAnalysis.KindStat(VaultSpaceAnalysis.Kind.VIDEO, 3, 2000000L), " 1.9 MB "))
        assertEquals("其它：0 个，0 B", VaultSpaceAnalysis.kindRowContentDescription549(VaultSpaceAnalysis.KindStat(VaultSpaceAnalysis.Kind.OTHER, -1, 0L), "0 B"))
        assertEquals("PDF：12 个，345.0 KB", VaultSpaceAnalysis.kindRowContentDescription549(VaultSpaceAnalysis.KindStat(VaultSpaceAnalysis.Kind.PDF, 12, 353280L), "345.0 KB"))
        // 与 kindLine 同源前缀（kindLine 本身不变：含负数原样口径由 68/既有锁死，549 只钳读屏）
        assertEquals("视频：3 个", VaultSpaceAnalysis.kindLine(VaultSpaceAnalysis.KindStat(VaultSpaceAnalysis.Kind.VIDEO, 3, 0L)))
        assertTrue(VaultSpaceAnalysis.kindRowContentDescription549(VaultSpaceAnalysis.KindStat(VaultSpaceAnalysis.Kind.VIDEO, 3, 0L), "1.9 MB").startsWith("视频：3 个，"))
    }

    @Test fun largestRowContentDescription549() {
        // 常规：名，大小，完整路径，点击定位（各段 trim）
        assertEquals("大电影.mp4，1.9 GB，视频/收藏/大电影.mp4，点击定位", VaultSpaceAnalysis.largestRowContentDescription549(" 大电影.mp4 ", " 1.9 GB ", "视频/收藏/大电影.mp4"))
        // 深路径完整保留不截断（视觉单行省略、读屏回全文）
        val deep = "a/b/c/d/e/f/g/深层目录里的文件.zip"
        assertTrue(VaultSpaceAnalysis.largestRowContentDescription549("深层目录里的文件.zip", "10.0 MB", deep).contains(deep))
        // 空大小省略大小段（直连路径）
        assertEquals("a.bin，根目录，点击定位", VaultSpaceAnalysis.largestRowContentDescription549("a.bin", "", ""))
        assertEquals("a.bin，根目录，点击定位", VaultSpaceAnalysis.largestRowContentDescription549("a.bin", "   ", "   "))
        // 空名回未命名、空路径回根目录（与 parentLabel 同口径）
        assertEquals("未命名，1.0 KB，根目录，点击定位", VaultSpaceAnalysis.largestRowContentDescription549("", "1.0 KB", ""))
        assertEquals("未命名，根目录，点击定位", VaultSpaceAnalysis.largestRowContentDescription549("  ", "", "  "))
    }

    @Test fun regression251_463_68_141() {
        // 251：无回收站汇总行与全量汇总行逐值不变
        assertEquals("共 6 个文件 · 1 个文件夹", VaultSpaceAnalysis.summaryLineWithoutTrash(report549(6, 1, 2)))
        assertEquals("共 6 个文件 · 1 个文件夹 · 回收站 2 个文件", VaultSpaceAnalysis.summaryLine(report549(6, 1, 2)))
        // 463：空态三分支不变（全零空、仅文件夹、其余空串走正常分支）
        assertEquals("保险箱是空的。", VaultSpaceAnalysis.emptySpaceText463(0, 0, 0))
        assertEquals("保险箱里只有文件夹，还没有文件。", VaultSpaceAnalysis.emptySpaceText463(0, 0, 3))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(1, 0, 0))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(0, 2, 0))
        assertEquals("", VaultSpaceAnalysis.emptySpaceText463(1, 0, 3))
        // 68：kindOf 分类与 parentLabel 根/链口径不变
        fun e(id: String, parentId: String?, name: String, dir: Boolean = false, size: Long = 0L) =
            VaultSpaceAnalysis.Entry(id, parentId, name, dir, size, false)
        assertEquals(VaultSpaceAnalysis.Kind.VIDEO, VaultSpaceAnalysis.kindOf("a.mp4", false))
        assertEquals(VaultSpaceAnalysis.Kind.PDF, VaultSpaceAnalysis.kindOf("a.pdf", false))
        assertEquals(VaultSpaceAnalysis.Kind.OTHER, VaultSpaceAnalysis.kindOf("文件夹", true))
        assertEquals("根目录", VaultSpaceAnalysis.parentLabel(e("z", null, "a.mp4", size = 1L)) { emptyList() })
        val parent = e("p", null, "视频夹", dir = true)
        assertEquals("视频夹", VaultSpaceAnalysis.parentLabel(e("z", "p", "a.mp4")) { id -> if (id == "p") listOf(parent) else emptyList() })
        // 141：analyze 计数（活跃/文件夹/回收站分离）与 largest 排序不变
        val entries = listOf(
            e("1", null, "b.mp4", size = 300L), e("2", null, "a.mp4", size = 300L),
            e("3", null, "c.pdf", size = 100L), e("4", null, "夹", dir = true),
            VaultSpaceAnalysis.Entry("5", null, "废.mp4", false, 999L, true)
        )
        val rep = VaultSpaceAnalysis.analyze(entries, topN = 2)
        assertEquals(3, rep.fileCount)
        assertEquals(1, rep.folderCount)
        assertEquals(1, rep.trashFileCount)
        assertEquals(999L, rep.trashBytes)
        assertEquals(listOf("2", "1"), rep.largest.map { it.id })
        assertFalse(rep.largest.any { it.id == "5" })
        // 锁定守卫静态：report==null 分支文案在界面层（VaultManager.spaceAnalysis 锁定回 null），549 纯逻辑不涉
        assertTrue(VaultSpaceAnalysis.overviewContentDescription549("0 B", report549(0, 0, 0)).contains("含回收站"))
    }
}
