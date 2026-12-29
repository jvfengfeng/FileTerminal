package me.zhanghai.android.files.vault

import me.zhanghai.android.files.filejob.ZipArchiveRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第200批：文件名与路径边界纯逻辑单测（断言手工复算）。
// VaultBatchRename 上限改按 UTF-8 字节计：预合成 e 的 UTF-8 为 2 字节、常用汉字为 3 字节、
// 某常用 emoji 为代理对 2 个 UTF-16 单元且 UTF-8 为 4 字节；段上限同值 255 字节。
class BmeBatch200NameByteLimitTest {

    @Test fun vaultBatchRenameUsesUtf8Bytes() {
        // ASCII：恰 255 字节合法、256 字节非法（与旧字符口径一致，无回归）
        assertTrue(VaultBatchRename.isValidName("a".repeat(255)))
        assertFalse(VaultBatchRename.isValidName("a".repeat(256)))
        // 预合成 e（2 字节）：127 个 = 254 字节合法、128 个 = 256 字节非法（旧按字符计两者皆放行）
        assertTrue(VaultBatchRename.isValidName("\u00E9".repeat(127)))
        assertFalse(VaultBatchRename.isValidName("\u00E9".repeat(128)))
        // 汉字（3 字节）：85 个 = 255 字节恰合法、86 个 = 258 字节非法
        assertTrue(VaultBatchRename.isValidName("\u4E2D".repeat(85)))
        assertFalse(VaultBatchRename.isValidName("\u4E2D".repeat(86)))
        // emoji（UTF-16 长度 2、UTF-8 4 字节）：63 个 = 252 字节合法、64 个 = 256 字节非法
        assertTrue(VaultBatchRename.isValidName("\uD83D\uDE00".repeat(63)))
        assertFalse(VaultBatchRename.isValidName("\uD83D\uDE00".repeat(64)))
    }

    @Test fun zipSegmentByteLimit() {
        // 常量手工复算：段上限 255
        assertEquals(255, ZipArchiveRules.MAX_SEGMENT_NAME_BYTES)
        assertFalse(ZipArchiveRules.segmentExceedsLimit(""))
        assertFalse(ZipArchiveRules.segmentExceedsLimit("a".repeat(255)))
        assertTrue(ZipArchiveRules.segmentExceedsLimit("a".repeat(256)))
        // 超长段整条目跳过返回 null（含嵌套路径与目录条目），正常短段不受影响
        assertNull(ZipArchiveRules.safeExtractPath("a".repeat(256) + ".txt"))
        assertNull(ZipArchiveRules.safeExtractPath("sub/" + "b".repeat(300)))
        assertNull(ZipArchiveRules.safeExtractPath("c".repeat(256) + "/"))
        val okPath = "sub/ok.txt"
        assertEquals(okPath, ZipArchiveRules.safeExtractPath(okPath))
        val exactPath = "d".repeat(255)
        assertEquals(exactPath, ZipArchiveRules.safeExtractPath(exactPath))
    }
}
