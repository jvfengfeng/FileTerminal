package me.zhanghai.android.files.library

import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch94ErrorMessageTest {

    @Test fun classify() {
        // 手工：按关键字优先级 空间>权限>不存在>已存在>只读>损坏>其他。
        assertEquals(ErrorMessageRules.Category.NO_SPACE, ErrorMessageRules.classify(IOException("No space left on device")))
        assertEquals(ErrorMessageRules.Category.NO_SPACE, ErrorMessageRules.classify(IOException("ENOSPC")))
        assertEquals(ErrorMessageRules.Category.PERMISSION, ErrorMessageRules.classify(IOException("Permission denied")))
        assertEquals(ErrorMessageRules.Category.PERMISSION, ErrorMessageRules.classify(IOException("EACCES")))
        assertEquals(ErrorMessageRules.Category.NOT_FOUND, ErrorMessageRules.classify(IOException("No such file or directory")))
        assertEquals(ErrorMessageRules.Category.NOT_FOUND, ErrorMessageRules.classify(FileNotFoundException("x")))
        assertEquals(ErrorMessageRules.Category.ALREADY_EXISTS, ErrorMessageRules.classify(IOException("File already exists")))
        assertEquals(ErrorMessageRules.Category.READ_ONLY, ErrorMessageRules.classify(IOException("Read-only file system")))
        assertEquals(ErrorMessageRules.Category.CORRUPT, ErrorMessageRules.classify(IOException("Invalid zip file")))
        assertEquals(ErrorMessageRules.Category.CORRUPT, ErrorMessageRules.classify(IOException("corrupt data")))
        assertEquals(ErrorMessageRules.Category.UNKNOWN, ErrorMessageRules.classify(IOException("something odd happened")))
        assertEquals(ErrorMessageRules.Category.UNKNOWN, ErrorMessageRules.classify(null))
        assertEquals(ErrorMessageRules.Category.UNKNOWN, ErrorMessageRules.classify(IOException()))
        // 优先级：同时含空间与权限按空间；同时含损坏与不存在按不存在（不存在先于损坏断言序）。
        assertEquals(ErrorMessageRules.Category.NO_SPACE, ErrorMessageRules.classify(IOException("No space left, permission denied")))
        assertEquals(ErrorMessageRules.Category.NOT_FOUND, ErrorMessageRules.classify(IOException("No such file, invalid zip")))
        // 大小写不敏感：NO SPACE LEFT 全大写亦归空间。
        assertEquals(ErrorMessageRules.Category.NO_SPACE, ErrorMessageRules.classify(IOException("NO SPACE LEFT")))
    }

    @Test fun truncateDetail() {
        // MAX_DETAIL_CHARS=60：60 字符原样、61 字符截 60+省略号、换行压空格、空白归空。
        assertEquals("", ErrorMessageRules.truncateDetail(null))
        assertEquals("", ErrorMessageRules.truncateDetail("   "))
        assertEquals("abc", ErrorMessageRules.truncateDetail("abc"))
        assertEquals("a b c", ErrorMessageRules.truncateDetail("a\nb\tc"))
        val sixty = "x".repeat(60)
        assertEquals(sixty, ErrorMessageRules.truncateDetail(sixty))
        val sixtyOne = "x".repeat(61)
        assertEquals("x".repeat(60) + "\u2026", ErrorMessageRules.truncateDetail(sixtyOne))
        assertEquals(61, ErrorMessageRules.truncateDetail(sixtyOne).length)
    }

    @Test fun describeFailure() {
        // 手工拼装：头=动作+（可选文件名）+失败；按类加原因与下一步；细节非空时括号附截断后原文。
        assertEquals(
            "\u5220\u9664\u201ca.txt\u201d\u5931\u8d25\uff1a\u5b58\u50a8\u7a7a\u95f4\u4e0d\u8db3\uff0c\u8bf7\u5148\u91ca\u653e\u7a7a\u95f4\u540e\u91cd\u8bd5\u3002(No space left on device)",
            ErrorMessageRules.describeFailure("\u5220\u9664", "a.txt", IOException("No space left on device"))
        )
        // 无文件名泛指：读取失败+通用请稍后重试；无消息时不带括号。
        assertEquals(
            "\u8bfb\u53d6\u5931\u8d25\uff1a\u8bf7\u7a0d\u540e\u91cd\u8bd5",
            ErrorMessageRules.describeFailure("\u8bfb\u53d6", null, IOException())
        )
        // 空动作回退“操作”；空白文件名视为无名。
        assertEquals(
            "\u64cd\u4f5c\u5931\u8d25\uff1a\u8bf7\u7a0d\u540e\u91cd\u8bd5\u3002(zap)",
            ErrorMessageRules.describeFailure("", "  ", IOException("zap"))
        )
        // 权限类带下一步明示。
        assertEquals(
            "\u5bfc\u51fa\u4e66\u7b7e\u5931\u8d25\uff1a\u6ca1\u6709\u6743\u9650\uff0c\u8bf7\u68c0\u67e5\u6587\u4ef6\u6240\u5728\u76ee\u5f55\u7684\u8bbf\u95ee\u6743\u9650\u540e\u91cd\u8bd5\u3002(Permission denied)",
            ErrorMessageRules.describeFailure("\u5bfc\u51fa\u4e66\u7b7e", null, IOException("Permission denied"))
        )
    }

    @Test fun readableMessage() {
        assertFalse(ErrorMessageRules.isReadableMessage(null))
        assertFalse(ErrorMessageRules.isReadableMessage(IOException()))
        assertFalse(ErrorMessageRules.isReadableMessage(IOException("java.io.IOException")))
        assertTrue(ErrorMessageRules.isReadableMessage(IOException("No space left on device")))
        assertTrue(ErrorMessageRules.isReadableMessage(IOException("zap")))
    }
}
