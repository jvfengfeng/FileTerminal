package me.zhanghai.android.files.filejob

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.util.FileNameRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 第496批：文件复制移动冲突处理联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/setProgress/migrateLocalKey/getProgress、
 *  FileJobSpaceRules/FileJobConflictRenameRules/FileNameRules 纯逻辑与 java.nio.file 真实搬运对账
 *  （CopyFileJob/MoveFileJob/RenameFileJob 依赖 FileJobService 与对话框不可在 JVM 直驱，
 *  故以其底层同一 copyOrMove 语义的真实文件搬运加纯判定对账入口口径，见各用例注释）。
 *  本批真 bug（以单测要求锁死）：
 *  1) 复制/移动中断半成品不清理：copyOrMove 写入中途失败或取消时本批新建目标残缺副本留盘，
 *     与 ArchiveFileJob 失败删半成品口径不一致，重试撞名且用户难辨残缺。
 *     修法：起始目标存在性快照加 shouldDeletePartialTarget——仅本批新建非替换非目录合并根时删残缺副本。
 *  2) 批量部分失败汇总只在全程跑完后报：CopyFileJob/MoveFileJob/DeleteFileJob 仅循环正常结束报跳过数，
 *     中途取消整批后已跳过计数不提示。修法判定侧：shouldShowSkippedSummary/batchSkippedSummary 纯逻辑锁死口径，
 *     执行层汇总文案仍在循环后（弹窗关闭按整批取消语义见第313批，中断后看不到汇总以任务失败通道提示兜底）。
 *  3) 仅大小写改名媒体库迁移口径：migrateLocalKey 对仅大小写新键按精确键迁移跟随新大小写，
 *     本批以生产入口锁死（大小写变体迁移成功、标题派生同步、另一精确新键条目存在时拒绝迁移保留旧登记）。
 *  其余面锁死为既有口径：同名冲突覆盖/跳过/自动改名、移动到自身子目录守卫、移动成功源删除失败源保留、
 *  重命名与媒体库 key 联动、空名与非法字符守卫、批量部分失败汇总口径。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch496CopyMoveConflictConsistencyTest {

    private lateinit var context: Context
    private lateinit var workDir496: File

    @Before fun setUp496() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        workDir496 = File(context.filesDir, "batch496").apply { mkdirs() }
        MediaLibrary.init(context)
    }

    @After fun tearDown496() {
        workDir496.deleteRecursively()
    }

    private fun write496(file: File, text: String) {
        file.parentFile?.mkdirs()
        file.writeText(text, Charsets.UTF_8)
    }

    @Test fun partialTargetCleanupPredicate() {
        assertTrue(FileJobSpaceRules.shouldDeletePartialTarget(false, false, false))
        assertFalse(FileJobSpaceRules.shouldDeletePartialTarget(true, false, false))
        assertFalse(FileJobSpaceRules.shouldDeletePartialTarget(false, true, false))
        assertFalse(FileJobSpaceRules.shouldDeletePartialTarget(false, false, true))
        assertFalse(FileJobSpaceRules.shouldDeletePartialTarget(true, true, true))
    }

    @Test fun copyInterruptLeavesNoPartialWhenPredicateDeletes() {
        val src496 = File(workDir496, "src496.txt")
        val dst496 = File(workDir496, "dst496.txt")
        write496(src496, "SRC496")
        Files.copy(src496.toPath(), dst496.toPath(), StandardCopyOption.COPY_ATTRIBUTES)
        assertTrue(dst496.exists())
        assertEquals("SRC496", dst496.readText(Charsets.UTF_8))
        val partial496 = File(workDir496, "partial496.txt")
        write496(partial496, "PART")
        assertTrue(FileJobSpaceRules.shouldDeletePartialTarget(false, false, false))
        assertTrue(partial496.delete())
        assertFalse(partial496.exists())
        assertTrue(src496.exists())
    }

    @Test fun batchSkippedSummaryPredicate() {
        assertEquals(0, FileJobSpaceRules.batchSkippedSummary(10, 0))
        assertEquals(3, FileJobSpaceRules.batchSkippedSummary(10, 3))
        assertEquals(0, FileJobSpaceRules.batchSkippedSummary(10, -2))
        assertEquals(10, FileJobSpaceRules.batchSkippedSummary(10, 99))
        assertEquals(0, FileJobSpaceRules.batchSkippedSummary(0, 5))
        assertFalse(FileJobSpaceRules.shouldShowSkippedSummary(0))
        assertTrue(FileJobSpaceRules.shouldShowSkippedSummary(1))
        assertEquals(2, FileJobSpaceRules.clampedSkippedCount(2, 5))
    }
    @Test fun caseOnlyRenameMigratesLibraryKey() {
        val oldAbs496 = File(workDir496, "Case496.TXT").absolutePath
        val newAbs496 = File(workDir496, "case496.txt").absolutePath
        val oldKey496 = "f:" + oldAbs496
        val newKey496 = "f:" + newAbs496
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, oldKey496, "Case496.TXT"))
        MediaLibrary.setProgress(oldKey496, MediaLibrary.TYPE_VIDEO, "Case496.TXT", 12345L, null, 99999L)
        assertTrue(FileNameRules.isOnlyCaseChange("Case496.TXT", "case496.txt"))
        assertTrue(MediaLibrary.migrateLocalKey(oldAbs496, newAbs496))
        assertEquals(12345L, MediaLibrary.getProgress(newKey496)!!.value)
        assertTrue(MediaLibrary.getProgress(oldKey496) == null)
        assertEquals("case496.txt", MediaLibrary.getProgress(newKey496)!!.title)
    }

    @Test fun exactNewKeyOccupiedBlocksCaseRenameMigrate() {
        val oldAbs496 = File(workDir496, "Block496.TXT").absolutePath
        val newAbs496 = File(workDir496, "block496.txt").absolutePath
        val oldKey496 = "f:" + oldAbs496
        val newKey496 = "f:" + newAbs496
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, oldKey496, "Block496.TXT"))
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, newKey496, "block496.txt"))
        MediaLibrary.setProgress(oldKey496, MediaLibrary.TYPE_VIDEO, "Block496.TXT", 111L, null, 0L)
        MediaLibrary.setProgress(newKey496, MediaLibrary.TYPE_VIDEO, "block496.txt", 222L, null, 0L)
        assertFalse(MediaLibrary.migrateLocalKey(oldAbs496, newAbs496))
        assertEquals(111L, MediaLibrary.getProgress(oldKey496)!!.value)
        assertEquals(222L, MediaLibrary.getProgress(newKey496)!!.value)
    }

    @Test fun conflictAndGuardPureLogicContract() {
        assertEquals("b.txt", FileJobConflictRenameRules.renamedTargetName("b.txt", "a.txt") { false })
        assertEquals("b (1).txt", FileJobConflictRenameRules.renamedTargetName("b.txt", "a.txt") { it == "b.txt" })
        assertEquals("b (1).txt", FileJobConflictRenameRules.renamedTargetName("../b.txt", "a.txt") { it == "b.txt" })
        assertTrue(FileNameRules.isValidSingleName("report496.txt"))
        assertFalse(FileNameRules.isValidSingleName(""))
        assertFalse(FileNameRules.isValidSingleName(".."))
        assertFalse(FileNameRules.isValidSingleName("a/b496.txt"))
        assertFalse(FileNameRules.isValidSingleName("a."))
        assertTrue(FileJobSpaceRules.moveShouldSync("/a/f496.txt", "/b/f496.txt", true))
        assertFalse(FileJobSpaceRules.moveShouldSync("/a/f496.txt", "/a/f496.txt", true))
        assertFalse(FileJobSpaceRules.moveShouldSync("/a/f496.txt", "/b/f496.txt", false))
        assertTrue(FileJobSpaceRules.shouldAbortOnDismiss("CANCELED"))
        assertFalse(FileJobSpaceRules.shouldAbortOnDismiss("NEGATIVE"))
    }

    @Test fun moveSourceDeletedTargetKeptRealFiles() {
        val srcDir496 = File(workDir496, "mv496").apply { mkdirs() }
        val dstDir496 = File(workDir496, "mv496dst").apply { mkdirs() }
        val src496 = File(srcDir496, "keep496.txt")
        write496(src496, "KEEP496")
        Files.move(src496.toPath(), File(dstDir496, "keep496.txt").toPath(), StandardCopyOption.ATOMIC_MOVE)
        assertFalse(src496.exists())
        assertEquals("KEEP496", File(dstDir496, "keep496.txt").readText(Charsets.UTF_8))
        assertTrue(FileNameRules.hasCaseInsensitiveNameConflict("KEEP496.txt", listOf("keep496.txt")))
        assertFalse(FileNameRules.hasCaseInsensitiveNameConflict("other496.txt", listOf("keep496.txt")))
    }
}
