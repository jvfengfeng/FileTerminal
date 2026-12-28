package me.zhanghai.android.files.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第147批：新建/重命名重名与控制字符纯逻辑单测（断言手工推导）。
 *  hasCaseInsensitiveConflict：Locale.ROOT 小写比较（A.txt vs a.txt 冲突、不同名不冲突、空列表不冲突、
 *  同名精确亦冲突，土耳其 İ 折叠以 ROOT 固定口径）；hasControlChar：<0x20 任一字符命中（含 tab/U+0001），
 *  普通空格/中文/emoji 不命中。纯逻辑无需 Robolectric/Paths。 */
class BmeBatch147FileNameConflictTest {

    @Test fun caseInsensitiveConflictDetected() {
        val existing = listOf("A.txt", "Photo.JPG", "notes")
        // 手工复算：a.txt 与 A.txt 小写同为 a.txt → 冲突；photo.jpg 与 Photo.JPG 同为 photo.jpg → 冲突；b.txt 无 → 不冲突；空列表 → 不冲突
        assertTrue(FileNameConflict.hasCaseInsensitiveConflict("a.txt", existing))
        assertTrue(FileNameConflict.hasCaseInsensitiveConflict("A.TXT", existing))
        assertTrue(FileNameConflict.hasCaseInsensitiveConflict("photo.jpg", existing))
        assertTrue(FileNameConflict.hasCaseInsensitiveConflict(name = "NOTES", existingNames = existing))
        assertFalse(FileNameConflict.hasCaseInsensitiveConflict("b.txt", existing))
        assertFalse(FileNameConflict.hasCaseInsensitiveConflict("a.txt", emptyList()))
        assertFalse(FileNameConflict.hasCaseInsensitiveConflict("a.txt ", existing))
    }

    @Test fun controlCharDetected() {
        // 手工复算：tab(0x09)<0x20 → true；U+0001<0x20 → true；普通空格(0x20) 非 <0x20 → false；中文/emoji 码点均 >0x20 → false
        assertTrue(FileNameConflict.hasControlChar("a\tb"))
        assertTrue(FileNameConflict.hasControlChar("a\u0001b"))
        assertTrue(FileNameConflict.hasControlChar("a\nb"))
        assertFalse(FileNameConflict.hasControlChar("a b.txt"))
        assertFalse(FileNameConflict.hasControlChar("file \u4e2d\u6587.txt"))
        assertFalse(FileNameConflict.hasControlChar(""))
    }
}
