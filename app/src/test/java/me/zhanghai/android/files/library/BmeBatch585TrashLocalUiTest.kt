package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第585批：本地回收站与恢复界面 UI 复查纯逻辑（手工核算）。
// 1) rowContentDescription585：本地行整句读屏（完整原名加完整原路径加完整状态串，空段过滤）。
// 2) restore/purgeButtonContentDescription585：行内两钮拼完整原名辨识对象（空名未命名条目，与保险箱 550 同口径）。
// 3) purgeConfirmContentDescription585：单条确认正文读屏回完整原名整句（视觉 337 截断与 392 句式不变）。
// 既有回归：392 状态色/确认去重、339 父目录中段省略与确认长名、244 父目录与状态拼接、318 恢复重名。
class BmeBatch585TrashLocalUiTest {

    private val day = 24L * 60L * 60L * 1000L
    private val now = 100L * day

    @Test fun rowContentDescription585Terms() {
        // 三段齐：完整原名，完整原路径，完整状态串（逗号连接，视觉中段省略与单行省略不影响读屏值）
        assertEquals(
            "秘密文件.jpg，/storage/emulated/0/DCIM，2026-01-01 10:00 · 剩余 15 天",
            TrashRules.rowContentDescription585("秘密文件.jpg", "/storage/emulated/0/DCIM/秘密文件.jpg", "2026-01-01 10:00 · 剩余 15 天")
        )
        // 各段 trim；父路径空只回名与状态；名空只回路径与状态；双侧空只回单侧
        assertEquals(
            "a.txt，剩余 15 天",
            TrashRules.rowContentDescription585("  a.txt  ", "", " 剩余 15 天 ")
        )
        assertEquals(
            "/sdcard/Download/a.txt，待清理",
            TrashRules.rowContentDescription585(null, " /sdcard/Download/a.txt ", "待清理")
        )
        assertEquals("a.txt", TrashRules.rowContentDescription585(" a.txt ", null, ""))
        assertEquals("", TrashRules.rowContentDescription585("", "  ", null))
        // 长原路径完整保留（区别于视觉 339 四十四字中段省略）
        val longPath = "/storage/emulated/0/Android/data/com.example/files/Download/秘密文件.jpg"
        val full = TrashRules.rowContentDescription585("秘密文件.jpg", longPath, "待清理")
        assertTrue(full.contains(longPath))
        assertTrue(full.startsWith("秘密文件.jpg，"))
    }

    @Test fun buttonContentDescriptions585() {
        assertEquals("恢复\"秘密文件.jpg\"，将移回原目录", TrashRules.restoreButtonContentDescription585("秘密文件.jpg"))
        assertEquals("彻底删除\"秘密文件.jpg\"，不可恢复", TrashRules.purgeButtonContentDescription585("秘密文件.jpg"))
        assertEquals("恢复\"a.txt\"，将移回原目录", TrashRules.restoreButtonContentDescription585("  a.txt  "))
        assertEquals("恢复\"未命名条目\"，将移回原目录", TrashRules.restoreButtonContentDescription585(null))
        assertEquals("彻底删除\"未命名条目\"，不可恢复", TrashRules.purgeButtonContentDescription585("   "))
        val longName = "a".repeat(40) + ".txt"
        assertEquals(44, longName.length)
        assertEquals("恢复\"$longName\"，将移回原目录", TrashRules.restoreButtonContentDescription585(longName))
        assertFalse(TrashRules.restoreButtonContentDescription585("a.txt").contains("不可恢复"))
        assertFalse(TrashRules.purgeButtonContentDescription585("a.txt").contains("移回原目录"))
    }

    @Test fun purgeConfirmContentDescription585Terms() {
        // 手工核算：确定删除“完整原名”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。
        assertEquals(
            "确定删除“秘密文件.jpg”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。",
            TrashRules.purgeConfirmContentDescription585("秘密文件.jpg")
        )
        assertEquals(
            "确定删除“a.txt”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。",
            TrashRules.purgeConfirmContentDescription585("  a.txt  ")
        )
        assertEquals(
            "确定删除“未命名条目”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。",
            TrashRules.purgeConfirmContentDescription585(null)
        )
        assertEquals(
            "确定删除“未命名条目”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。",
            TrashRules.purgeConfirmContentDescription585("  ")
        )
        // 长名完整保留；视觉口径不变（337 保尾二十八字、392 去重句式不含确定彻底删除长串）
        val longName = "a".repeat(40) + ".txt"
        assertTrue(TrashRules.purgeConfirmContentDescription585(longName).contains(longName))
        assertEquals(28, DialogText.confirmNameText337(longName).length)
        val body392 = "确定删除“" + DialogText.confirmNameText337("a.txt") + "”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。"
        assertEquals(40, body392.length)
        assertFalse(body392.contains("确定彻底删除"))
    }

    @Test fun regression392_339_244_318() {
        // 392：真过期 error 色、未知时间不染
        assertTrue(TrashRules.statusUsesError392(now - 30L * day, now))
        assertFalse(TrashRules.statusUsesError392(now - 29L * day, now))
        assertFalse(TrashRules.statusUsesError392(0L, now))
        // 339：父目录中段省略四十四字不变、确认保尾截断不变
        assertEquals("/storage/emulated/0/DCIM", TrashRules.displayParentPath339("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals(44, TrashRules.displayParentPath339("/storage/emulated/0/Android/data/com.example/files/Download/photo.jpg").length)
        // 244：状态拼接（时间加剩余、文件夹段、过期）不变
        assertEquals("2026-01-01 10:00 · 剩余 15 天", TrashRules.deletedStatusText("2026-01-01 10:00", false, now - 15L * day, now))
        assertEquals("2026-01-01 10:00 · 文件夹 · 剩余 15 天", TrashRules.deletedStatusText("2026-01-01 10:00", true, now - 15L * day, now))
        assertEquals("已过期，待清理", TrashRules.deletedStatusText("", false, now - 30L * day, now))
        assertEquals("未知时间 · 待清理", TrashRules.deletedStatusText("未知时间", false, 0L, now))
        // 318：恢复重名大小写不敏感编号不变
        assertEquals("A (1).TXT", TrashRules.restoreTargetName("A.TXT", setOf("a.txt")))
        assertEquals("a.txt", TrashRules.restoreTargetName("a.txt", setOf("b.txt")))
    }
}
