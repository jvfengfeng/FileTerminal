package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch290VaultIntegrityBoundaryTest {

    @Test fun orphanBlobNamesKeepsIndexedAndTrashIds() {
        // 手工核算：索引 id（含回收站待恢复 id）保留 .bin；孤儿 .bin 与非 .bin 遗留入待删集；排序后返
        assertEquals(
            listOf(" stray.tmp", "dead.bin"),
            VaultIntegrity.orphanBlobNames(listOf("a1.bin", "b2.bin", "dead.bin", " stray.tmp"), listOf("a1", "b2"))
        )
        assertEquals(emptyList<String>(), VaultIntegrity.orphanBlobNames(null, listOf("a1")))
        assertEquals(emptyList<String>(), VaultIntegrity.orphanBlobNames(emptyList(), null))
        assertEquals(listOf("x.bin"), VaultIntegrity.orphanBlobNames(listOf("x.bin"), null))
        assertEquals(emptyList<String>(), VaultIntegrity.orphanBlobNames(listOf("x.bin"), listOf("x")))
        // 空文件名跳过不入待删集
        assertEquals(emptyList<String>(), VaultIntegrity.orphanBlobNames(listOf(""), listOf("x")))
    }

    @Test fun orphanIssuesDetectsCyclesWithoutHarmingNormalChains() {
        // 手工核算：正常链（根 null 与目录父）不误报；缺父、文件父、环上节点判孤儿
        val normal = listOf(
            IntegrityNodeView("r", null, "root", true),
            IntegrityNodeView("d", "r", "dir", true),
            IntegrityNodeView("f", "d", "ok.txt", false)
        )
        assertEquals(0, VaultIntegrity.orphanIssues(normal).size)
        val bad = listOf(
            IntegrityNodeView("r", null, "root", true),
            IntegrityNodeView("m", "ghost", "missing.txt", false),
            IntegrityNodeView("g", "r", "fileparent.txt", false),
            IntegrityNodeView("c", "g", "child.txt", false)
        )
        assertEquals(listOf("child.txt", "missing.txt"), VaultIntegrity.orphanIssues(bad).map { it.fileName })
        val cycle = listOf(
            IntegrityNodeView("a", "b", "甲", true),
            IntegrityNodeView("b", "a", "乙", true),
            IntegrityNodeView("s", "s", "自指", false)
        )
        assertEquals(listOf("乙", "甲", "自指"), VaultIntegrity.orphanIssues(cycle).map { it.fileName })
    }

    @Test fun displayIssuesCapsAtTwoHundred() {
        // 手工核算：上限 200；等量不截断、超量展示 200 且剩余计数为总量减 200，摘要计数口径不变
        assertEquals(200, VaultIntegrity.MAX_DISPLAY_ISSUES)
        val many = (1..250).map { VaultIntegrity.Issue("f" + it + ".bin", VaultIntegrity.Kind.BLOB_MISSING) }
        assertEquals(200, VaultIntegrity.displayIssues(many).size)
        assertEquals(50, VaultIntegrity.truncatedIssueCount(many))
        assertEquals("…另有 50 个问题未逐一显示", VaultIntegrity.truncatedIssueLine(many))
        val exact = (1..200).map { VaultIntegrity.Issue("f" + it, VaultIntegrity.Kind.SIZE_MISMATCH) }
        assertEquals(200, VaultIntegrity.displayIssues(exact).size)
        assertEquals(0, VaultIntegrity.truncatedIssueCount(exact))
        assertEquals("", VaultIntegrity.truncatedIssueLine(exact))
        assertEquals(0, VaultIntegrity.displayIssues(null).size)
        assertTrue(VaultIntegrity.displayIssues(many).first().fileName == "f1.bin")
    }
}
