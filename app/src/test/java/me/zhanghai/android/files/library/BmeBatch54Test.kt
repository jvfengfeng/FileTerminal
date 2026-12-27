package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class BmeBatch54Test {

    // ---- 功能1：SHA-256 已知向量（写死断言） ----

    @Test fun sha256EmptyKnownVector() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            FileHash.sha256Hex(ByteArray(0))
        )
        val (hex, size) = FileHash.computeSha256(ByteArrayInputStream(ByteArray(0)))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hex)
        assertEquals(0L, size)
    }

    @Test fun sha256AbcKnownVector() {
        val abc = "abc".toByteArray(Charsets.UTF_8)
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            FileHash.sha256Hex(abc)
        )
        val (hex, size) = FileHash.computeSha256(ByteArrayInputStream(abc))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
        assertEquals(3L, size)
    }

    @Test fun hashFormatAndExpectedNormalize() {
        assertEquals("00ff0a", FileHash.formatHex(byteArrayOf(0x00, 0xFF.toByte(), 0x0A)))
        assertEquals("abcdef", FileHash.normalizeExpected("  AB CD\tEF\n"))
        assertEquals("abcdef", FileHash.normalizeExpected("0xABCDEF"))
        assertEquals("", FileHash.normalizeExpected("   "))
        val actual = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(FileHash.Compare.MATCH, FileHash.compare(actual, " BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD "))
        assertEquals(FileHash.Compare.MISMATCH, FileHash.compare(actual, "00"))
        assertEquals(FileHash.Compare.EMPTY_EXPECTED, FileHash.compare(actual, "  "))
        assertEquals("与期望值一致", FileHash.compareText(FileHash.Compare.MATCH))
        assertEquals("与期望值不一致", FileHash.compareText(FileHash.Compare.MISMATCH))
        assertEquals("请输入期望值进行比对", FileHash.compareText(FileHash.Compare.EMPTY_EXPECTED))
    }

    @Test fun hashProgressAndSizeText() {
        assertEquals(0, FileHash.progressPercent(0L, 0L).let { if (it == -1) 0 else it })
        assertEquals(-1, FileHash.progressPercent(10L, 0L))
        assertEquals(50, FileHash.progressPercent(50L, 100L))
        assertEquals(100, FileHash.progressPercent(200L, 100L))
        assertEquals("已读取 512 B", FileHash.progressText(512L, 0L))
        assertEquals("已读取 50.0 KB（50%）", FileHash.progressText(51200L, 102400L))
        assertEquals("未知大小", FileHash.formatBytes(-1L))
        assertEquals("512 B", FileHash.formatBytes(512L))
        assertEquals("1.0 KB", FileHash.formatBytes(1024L))
        assertEquals(
            "「a.txt」的 SHA-256（3 B）：\nba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            FileHash.resultText("a.txt", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", 3L)
        )
    }

    @Test fun hashStreamingCancelAndLockAbort() {
        val ex1 = runCatching { FileHash.computeSha256(ByteArrayInputStream(ByteArray(10)), isCancelled = { true }) }
        assertTrue(ex1.exceptionOrNull() is FileHash.CancelledException)
        val ex2 = runCatching { FileHash.computeSha256(ByteArrayInputStream(ByteArray(10)), isCancelled = { false }, stillValid = { false }) }
        assertTrue(ex2.exceptionOrNull() is FileHash.LockedException)
        // 取消检查在读之前：已取消则一块也不应被读出（进度回调不应触发）
        var progressCalls = 0
        runCatching { FileHash.computeSha256(ByteArrayInputStream(ByteArray(10)), { true }, { true }) { progressCalls++ } }
        assertEquals(0, progressCalls)
    }

    // ---- 功能2：批量重命名生成规则 ----

    private fun sequenceRule(start: Int = 1, digits: Int = 2, base: String = "file") =
        BatchRename.Rule(mode = BatchRename.Mode.SEQUENCE, baseName = base, startIndex = start, digits = digits)

    @Test fun sequencePaddingAndExtension() {
        assertEquals("file01.txt", BatchRename.generate("a.txt", sequenceRule(), 0))
        assertEquals("file02.txt", BatchRename.generate("b.txt", sequenceRule(), 1))
        assertEquals("file10", BatchRename.generate("c", sequenceRule(), 9))
        assertEquals("file007.md", BatchRename.generate("x.md", sequenceRule(start = 7, digits = 3), 0))
        assertEquals("file100.txt", BatchRename.generate("y.txt", sequenceRule(start = 98, digits = 2), 2))
    }

    @Test fun replaceWithAndWithoutExtension() {
        val withExt = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "old", replacementText = "new", includeExtension = true)
        val withoutExt = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "old", replacementText = "new", includeExtension = false)
        assertEquals("new.txt", BatchRename.generate("old.txt", withExt, 0))
        assertEquals("new.txt", BatchRename.generate("old.txt", withoutExt, 0))
        // 查找串出现在扩展名里：不含扩展名模式不应命中
        assertEquals("a.old", BatchRename.generate("a.old", withoutExt, 0))
        assertEquals("a.new", BatchRename.generate("a.old", withExt, 0))
        // 无命中：原样返回
        assertEquals("keep.txt", BatchRename.generate("keep.txt", withExt, 0))
        // 空查找串：原样返回
        val emptyFind = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "", replacementText = "x", includeExtension = true)
        assertEquals("keep.txt", BatchRename.generate("keep.txt", emptyFind, 0))
    }

    @Test fun affixKeepsExtension() {
        val rule = BatchRename.Rule(mode = BatchRename.Mode.AFFIX, prefix = "pre_", suffix = "_suf")
        assertEquals("pre_doc_suf.txt", BatchRename.generate("doc.txt", rule, 0))
        assertEquals("pre_README_suf", BatchRename.generate("README", rule, 0))
        assertEquals(".txt", BatchRename.extensionOf("a.txt"))
        assertEquals("", BatchRename.extensionOf("README"))
        assertEquals("a", BatchRename.baseOf("a.txt"))
        assertEquals("README", BatchRename.baseOf("README"))
    }

    // ---- 功能2：冲突检测 ----

    @Test fun conflictDuplicateInBatch() {
        val plan = BatchRename.buildPlan(
            oldNames = listOf("a.txt", "b.txt"),
            dirKeys = listOf("/d", "/d"),
            existingByDir = mapOf("/d" to setOf("a.txt", "b.txt")),
            rule = sequenceRule(base = "same", digits = 0, start = 1)
        )
        // SEQUENCE 带序号必然不同；用 REPLACE 删除 "a" 让 ab.txt 与 aab.txt 都变成 b.txt（两者都真改名）
        val plan2 = BatchRename.buildPlan(
            oldNames = listOf("ab.txt", "aab.txt"),
            dirKeys = listOf("/d", "/d"),
            existingByDir = mapOf("/d" to setOf("ab.txt", "aab.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "", includeExtension = false)
        )
        assertEquals("b.txt", plan2[0].newName)
        assertEquals("b.txt", plan2[1].newName)
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, plan2[0].issue)
        assertEquals(BatchRename.Issue.DUPLICATE_IN_BATCH, plan2[1].issue)
        assertTrue(BatchRename.hasBlockingConflict(plan2))
        assertTrue(plan.all { !it.isConflict })
    }

    @Test fun conflictWithExistingFile() {
        val plan = BatchRename.buildPlan(
            oldNames = listOf("a.txt"),
            dirKeys = listOf("/d"),
            existingByDir = mapOf("/d" to setOf("a.txt", "taken.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "taken", includeExtension = false)
        )
        assertEquals("taken.txt", plan[0].newName)
        assertEquals(BatchRename.Issue.EXISTS_IN_DIRECTORY, plan[0].issue)
        // 改名目标就是自己（UNCHANGED）不算与现有文件冲突
        val selfPlan = BatchRename.buildPlan(
            oldNames = listOf("a.txt"),
            dirKeys = listOf("/d"),
            existingByDir = mapOf("/d" to setOf("a.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "zzz", replacementText = "q", includeExtension = true)
        )
        assertEquals(BatchRename.Issue.UNCHANGED, selfPlan[0].issue)
        assertFalse(BatchRename.hasBlockingConflict(selfPlan))
    }

    @Test fun conflictEmptyInvalidAndCrossDir() {
        val emptyPlan = BatchRename.buildPlan(
            oldNames = listOf("a.txt"),
            dirKeys = listOf("/d"),
            existingByDir = mapOf("/d" to setOf("a.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "", includeExtension = false)
        )
        assertEquals(".txt", emptyPlan[0].newName)
        // ".txt" 作为文件名：baseOf 视为无扩展名整体，但合法性非空且不含分隔符，故不算 EMPTY；这里验证 INVALID 路径
        val invalidPlan = BatchRename.buildPlan(
            oldNames = listOf("a.txt"),
            dirKeys = listOf("/d"),
            existingByDir = mapOf("/d" to setOf("a.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "x/y", includeExtension = false)
        )
        assertEquals(BatchRename.Issue.INVALID_CHARS, invalidPlan[0].issue)
        // 空名：AFFIX 把基名替换为空且无扩展名
        val emptyNamePlan = BatchRename.buildPlan(
            oldNames = listOf("a"),
            dirKeys = listOf("/d"),
            existingByDir = mapOf("/d" to setOf("a")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "", includeExtension = true)
        )
        assertEquals(BatchRename.Issue.EMPTY_NAME, emptyNamePlan[0].issue)
        // 不同目录同新名不算批内重复
        val crossPlan = BatchRename.buildPlan(
            oldNames = listOf("a.txt", "b.txt"),
            dirKeys = listOf("/d1", "/d2"),
            existingByDir = mapOf("/d1" to setOf("a.txt"), "/d2" to setOf("b.txt")),
            rule = BatchRename.Rule(mode = BatchRename.Mode.REPLACE, findText = "a", replacementText = "b", includeExtension = false)
        )
        assertEquals(null, crossPlan[0].issue)
        assertEquals(BatchRename.Issue.UNCHANGED, crossPlan[1].issue)
        assertFalse(BatchRename.hasBlockingConflict(crossPlan))
    }

    @Test fun issueAndResultTexts() {
        assertEquals("新名为空", BatchRename.issueText(BatchRename.Issue.EMPTY_NAME))
        assertEquals("新名含非法字符", BatchRename.issueText(BatchRename.Issue.INVALID_CHARS))
        assertEquals("批内新名重复", BatchRename.issueText(BatchRename.Issue.DUPLICATE_IN_BATCH))
        assertEquals("同目录已有同名文件", BatchRename.issueText(BatchRename.Issue.EXISTS_IN_DIRECTORY))
        assertEquals("名称未变，将跳过", BatchRename.issueText(BatchRename.Issue.UNCHANGED))
        assertEquals("批量重命名完成：成功 3 项", BatchRename.resultText(3, emptyList()))
        assertEquals(
            "批量重命名完成：成功 1 项，失败 1 项（b.txt：权限不足）",
            BatchRename.resultText(1, listOf("b.txt：权限不足"))
        )
        assertFalse(BatchRename.isValidName(""))
        assertFalse(BatchRename.isValidName("a/b"))
        assertFalse(BatchRename.isValidName(".."))
        assertTrue(BatchRename.isValidName("normal name.txt"))
    }
}
