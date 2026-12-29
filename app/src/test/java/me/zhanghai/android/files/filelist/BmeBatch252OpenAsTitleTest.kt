package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.filejob.FileJobNotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch252OpenAsTitleTest {

    @Test fun shortAndBoundaryNamesUnchanged() {
        assertEquals("", FileJobNotificationRules.displaySourceName(null))
        assertEquals("", FileJobNotificationRules.displaySourceName("   "))
        assertEquals("a.txt", FileJobNotificationRules.displaySourceName("a.txt"))
        val exact = "1234567890123456789012345678"
        assertEquals(28, exact.length)
        assertEquals(exact, FileJobNotificationRules.displaySourceName(exact))
    }

    @Test fun longNameKeepsShortExtensionWithinLimit() {
        val name = "abcdefghijklmnopqrstuvwxyz0123456789.jpg"
        assertEquals(40, name.length)
        val shown = FileJobNotificationRules.displaySourceName(name)
        assertEquals(28, shown.length)
        assertEquals("\u2026nopqrstuvwxyz0123456789.jpg", shown)
        assertTrue(shown.endsWith(".jpg"))
    }

    @Test fun longNameWithoutExtensionTruncatesTail() {
        val name = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"
        assertEquals(42, name.length)
        assertEquals("\u2026pqrstuvwxyz0123456789ABCDEF", FileJobNotificationRules.displaySourceName(name))
    }
}
