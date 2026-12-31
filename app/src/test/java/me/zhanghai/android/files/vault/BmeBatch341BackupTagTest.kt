package me.zhanghai.android.files.vault

import me.zhanghai.android.files.library.LoadFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第341批 保险箱备份导出与标签界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch341BackupTagTest {

    @Test fun backupBusyTextKeepsNameOnly() {
        // 忙碌文案只留动词与当前条目短名，不再拼原始 done/total（进度条承载比例）
        assertEquals("正在导出加密备份…", LoadFeedback.backupProgressText341(null))
        assertEquals("正在导出加密备份…", LoadFeedback.backupProgressText341(""))
        assertEquals("正在导出加密备份…", LoadFeedback.backupProgressText341("  "))
        assertEquals("正在导出加密备份… b/ab.bin", LoadFeedback.backupProgressText341("b/ab.bin"))
        // 长名沿用 28 字截尾（27 字加省略号），整体为动词加空格加 28 字
        val shown = LoadFeedback.backupProgressText341("b/" + "a".repeat(40) + ".bin")
        assertEquals("正在导出加密备份… b/" + "a".repeat(25) + "…", shown)
        assertEquals(38, shown.length)
        assertTrue(!shown.contains(".bin"))
        // 进度条比例口径回归不变
        assertEquals(0.5f, LoadFeedback.fraction(5L, 10L))
        assertEquals(null, LoadFeedback.fraction(0L, 10L))
    }

    @Test fun failureDisplayCappedAt120() {
        // 备份失败展示：120 字内原样（trim 后），超限首 59 字加省略号加尾 60 字共 120 字
        assertEquals("", VaultBackupRules.displayFailure341(null))
        assertEquals("", VaultBackupRules.displayFailure341("  "))
        assertEquals("校验备份失败：短错", VaultBackupRules.displayFailure341(" 校验备份失败：短错 "))
        val long = "X".repeat(130)
        val shown = VaultBackupRules.displayFailure341(long)
        assertEquals("X".repeat(59) + "…" + "X".repeat(60), shown)
        assertEquals(120, shown.length)
        // problemText 经同一上限：短详情原样（既有第59批口径不变），长详情被钳
        assertEquals("备份文件校验和不一致：index.bin", VaultBackupRules.problemText(VaultBackupRules.Problem.HASH_MISMATCH, "index.bin"))
        assertEquals("备份包含清单外的多余文件", VaultBackupRules.problemText(VaultBackupRules.Problem.EXTRA_FILE, ""))
        val longProblem = VaultBackupRules.problemText(VaultBackupRules.Problem.TRAVERSAL, "b/" + "a".repeat(110) + ".bin")
        assertEquals(120, longProblem.length)
        assertTrue(longProblem.startsWith("备份包含非法路径条目"))
    }

    @Test fun commonTagsLineCappedWithCount() {
        // 批量标签已有标签行：规范化后整串 90 字内原样，超限按整标签容纳后加省略与共 N 个
        assertEquals("", VaultTags.commonTagsText341(null))
        assertEquals("", VaultTags.commonTagsText341(emptyList()))
        assertEquals("#one #two #three", VaultTags.commonTagsText341(listOf("one", "two", "three")))
        assertEquals("#a #b", VaultTags.commonTagsText341(listOf(" a ", "B")))
        // 单标签超 24 字先规范化截断（既有 MAX_TAG_LENGTH 口径不变）
        assertEquals("#" + "x".repeat(24), VaultTags.commonTagsText341(listOf("x".repeat(30))))
        // 8 个长标签：每件 25 字（井号加 24 字），前三件共 77 字加后缀恰不超 90，第四件容不下停
        val tags = (0 until 8).map { "tag%02d".format(it) + "y".repeat(20) }
        val shown = VaultTags.commonTagsText341(tags)
        assertEquals("#tag00" + "y".repeat(19) + " #tag01" + "y".repeat(19) + " #tag02" + "y".repeat(19) + " …共8个", shown)
        assertEquals(82, shown.length)
        // 下限与节流口径回归（本批不改）：暗码下限 6 位、节流行只报秒数
        assertEquals(6, PasscodeChange.MIN_LENGTH)
        assertEquals("尝试次数过多，请 42 秒后再试", PasscodeInputRules.tooManyAttemptsLine(42L))
    }
}