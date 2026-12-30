package me.zhanghai.android.files.filejob

import me.zhanghai.android.files.library.ErrorMessageRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// 第285批：手工复算严格穿越口径、超限文案数值与加密归类优先级，与新增纯逻辑逐字对账
class BmeBatch285ArchiveBoundaryTest {

    @Test fun traversalStrictnessPreserved() {
        // 手工核算：内部回退段亦拒（第67/139批严格口径，不放宽为折叠）；栈空回退、绝对、盘符、超长段皆拒
        assertNull(ZipArchiveRules.safeExtractPath("a/../evil"))
        assertNull(ZipArchiveRules.safeExtractPath("../evil"))
        assertNull(ZipArchiveRules.safeExtractPath("a/../../evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("/abs/evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("C:/evil.txt"))
        assertNull(ZipArchiveRules.safeExtractPath("\\\\server\\share\\evil.txt"))
        assertEquals("sub/ok.txt", ZipArchiveRules.safeExtractPath("sub/ok.txt"))
        assertEquals("a/b.txt", ZipArchiveRules.safeExtractPath("a//./b.txt"))
    }

    @Test fun totalLimitMessageHasValue() {
        // 手工核算：MAX=4GiB，4GiB/1GiB=4，文案含数值 4GB 与整包中止语义
        assertEquals(4294967296L, ZipArchiveRules.MAX_EXTRACT_TOTAL_BYTES)
        assertEquals("解压总大小超过上限（4GB），已中止解压", ZipArchiveRules.extractTotalLimitMessage())
        assertTrue(ZipArchiveRules.totalExceedsLimit(4294967297L))
    }

    @Test fun encryptedMessagesClassifyAsPassword() {
        // 手工核算：encrypted/decrypt 关键字先于 zip 损坏归类（密码检查在损坏之前），故含 zip 的加密串仍归密码
        assertEquals(ErrorMessageRules.Category.PASSWORD, ErrorMessageRules.classify(IOException("Encrypted zip entry")))
        assertEquals(ErrorMessageRules.Category.PASSWORD, ErrorMessageRules.classify(IOException("failed to decrypt archive")))
        assertEquals(ErrorMessageRules.Category.PASSWORD, ErrorMessageRules.classify(IOException("Incorrect passphrase")))
        assertEquals(ErrorMessageRules.Category.CORRUPT, ErrorMessageRules.classify(IOException("Invalid zip file")))
    }
}
