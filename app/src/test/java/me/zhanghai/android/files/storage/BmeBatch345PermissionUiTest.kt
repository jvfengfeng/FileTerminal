package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch345PermissionUiTest {
    @Test fun displayNameClampsTo24() {
        assertEquals("", StorageAccessRules.lostGrantDisplayName345(null))
        assertEquals("", StorageAccessRules.lostGrantDisplayName345("  "))
        assertEquals("SD卡", StorageAccessRules.lostGrantDisplayName345(" SD卡 "))
        assertEquals("a".repeat(24), StorageAccessRules.lostGrantDisplayName345("a".repeat(24)))
        assertEquals("a".repeat(23) + "…", StorageAccessRules.lostGrantDisplayName345("a".repeat(25)))
        assertEquals("a".repeat(23) + "…", StorageAccessRules.lostGrantDisplayName345("a".repeat(40)))
    }
    @Test fun lostGrantHintsClampLongName() {
        assertEquals("该存储的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint(null))
        assertEquals("“SD卡”的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint(" SD卡 "))
        assertEquals("“" + "a".repeat(23) + "…”的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantHint("a".repeat(40)))
        assertEquals(41, StorageAccessRules.lostGrantHint("a".repeat(40)).length)
        assertEquals("“相册”的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantSummary(3, listOf("相册")))
        assertEquals("“" + "a".repeat(23) + "…”等 3 项授权已失效，请重新授权后使用", StorageAccessRules.lostGrantSummary(5, listOf("a".repeat(40), "b", "c")))
        assertEquals("“SD卡”的授权保存失败，未添加该存储，请重新选择文件夹后重试", StorageAccessRules.persistFailedHint(" SD卡 "))
        assertEquals("授权保存失败，未添加该存储，请重新选择文件夹后重试", StorageAccessRules.persistFailedHint(null))
    }
    @Test fun notificationPromptUsesSessionThrottle() {
        // 第345批：通知引导与存储同口径会话节流——0 次可弹、1 次后不再弹、钳制复用存储口径
        assertEquals(1, StorageAccessRules.MAX_PROMPTS_PER_SESSION)
        assertTrue(StorageAccessRules.shouldPromptAgain(0, false))
        assertFalse(StorageAccessRules.shouldPromptAgain(1, false))
        assertEquals(1, StorageAccessRules.clampPromptCount(99))
        assertEquals(0, StorageAccessRules.clampPromptCount(-1))
    }
}
