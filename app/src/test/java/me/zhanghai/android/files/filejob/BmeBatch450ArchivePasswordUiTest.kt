package me.zhanghai.android.files.filejob

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch450ArchivePasswordUiTest {
    @Test fun progressTextTruncation() {
        assertEquals("", FileJobNotificationRules.extractProgressText450(null))
        assertEquals("a.txt", FileJobNotificationRules.extractProgressText450("dir/a.txt"))
        val out450 = FileJobNotificationRules.extractProgressText450("dir/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.txt")
        assertEquals(28, out450.length)
        assertEquals("…aaaaaaaaaaaaaaaaaaaaaaa.txt", out450)
        assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbb", FileJobNotificationRules.extractProgressText450("bbbbbbbbbbbbbbbbbbbbbbbbbbbb"))
    }
    @Test fun passwordNoticeGate() {
        assertEquals("空密码不可继续，请输入密码", FileJobNotificationRules.passwordInputNotice450(0))
        assertEquals("空密码不可继续，请输入密码", FileJobNotificationRules.passwordInputNotice450(-3))
        assertEquals("", FileJobNotificationRules.passwordInputNotice450(1))
        assertEquals("", FileJobNotificationRules.passwordInputNotice450(12))
    }
    @Test fun regressions() {
        assertEquals("a.txt", FileJobNotificationRules.extractProgressText("dir/a.txt"))
        assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbb", FileJobNotificationRules.displaySourceName("bbbbbbbbbbbbbbbbbbbbbbbbbbbb"))
    }
}

