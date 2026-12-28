package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.LongPressSpeed
import me.zhanghai.android.files.ui.reader.ReaderRestReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch10Test {

    // ---- 任务 1 阅读休息提醒计时纯逻辑（三阅读器共用） ----
    @Test fun readerRestReminderRules() {
        // 档位合法值与恢复钳制（非法存量回退默认 30 分钟）
        assertEquals(0, ReaderRestReminder.restoreMinutes(0))
        assertEquals(30, ReaderRestReminder.restoreMinutes(30))
        assertEquals(60, ReaderRestReminder.restoreMinutes(60))
        assertEquals(30, ReaderRestReminder.restoreMinutes(45))
        assertEquals(30, ReaderRestReminder.restoreMinutes(-1))
        assertEquals(30, ReaderRestReminder.restoreMinutes(999))
        // 阈值换算（关闭为 0）
        assertEquals(0L, ReaderRestReminder.thresholdMs(0))
        assertEquals(30 * 60_000L, ReaderRestReminder.thresholdMs(30))
        assertEquals(60 * 60_000L, ReaderRestReminder.thresholdMs(60))
        assertEquals(30 * 60_000L, ReaderRestReminder.thresholdMs(45))
        // 是否提示：关闭永不提示；未满不提示；满阈值（含恰好）提示
        assertFalse(ReaderRestReminder.shouldPrompt(Long.MAX_VALUE, 0))
        assertFalse(ReaderRestReminder.shouldPrompt(29 * 60_000L, 30))
        assertTrue(ReaderRestReminder.shouldPrompt(30 * 60_000L, 30))
        assertTrue(ReaderRestReminder.shouldPrompt(45 * 60_000L, 30))
        assertFalse(ReaderRestReminder.shouldPrompt(59 * 60_000L, 60))
        assertTrue(ReaderRestReminder.shouldPrompt(60 * 60_000L, 60))
        assertFalse(ReaderRestReminder.shouldPrompt(-1L, 30))
        // 文案
        assertEquals("关闭", ReaderRestReminder.limitLabel(0))
        assertEquals("30 分钟", ReaderRestReminder.limitLabel(30))
        assertEquals("60 分钟", ReaderRestReminder.limitLabel(60))
        assertEquals("30 分钟", ReaderRestReminder.limitLabel(45))
    }

    // ---- 任务 2 媒体库失效条目检测纯逻辑 ----
    @Test fun staleLibraryItemsDetection() {
        val existingLocal = setOf("/a/movie.mp4", "/b/novel.txt")
        val existingVault = setOf("node1", "node2")
        val keys = listOf(
            "f:/a/movie.mp4", "f:/old/gone.mp4", "f:/b/novel.txt",
            "v:node1", "v:nodeGone", "v:node2", "", "f:/old/gone.mp4"
        )
        // 解锁：本地缺失与保险箱节点缺失均判失效（去重、保持顺序），空 key 跳过
        val unlocked = StaleLibraryItems.detect(keys, vaultUnlocked = true,
            localExists = { it in existingLocal }, vaultNodeExists = { it in existingVault })
        assertEquals(listOf("f:/old/gone.mp4", "v:nodeGone"), unlocked.staleKeys)
        // 第 108 批去重后计数口径：本地唯一 key 共 3（movie/novel 计入、gone 计入一次，重复的 gone 第二次不重复计）；空 key 不计。保险箱唯一 3（node1/nodeGone/node2）
        assertEquals(3, unlocked.checkedLocalCount)
        assertEquals(3, unlocked.checkedVaultCount)
        assertTrue(unlocked.hasStale)
        // 上锁：保险箱条目不检测、不判失效（仅本地）
        val locked = StaleLibraryItems.detect(keys, vaultUnlocked = false,
            localExists = { it in existingLocal }, vaultNodeExists = { it in existingVault })
        assertEquals(listOf("f:/old/gone.mp4"), locked.staleKeys)
        assertEquals(3, locked.checkedLocalCount)
        assertEquals(0, locked.checkedVaultCount)
        // 全部存在时无失效
        val ok = StaleLibraryItems.detect(listOf("f:/a/movie.mp4", "v:node1"), vaultUnlocked = true,
            localExists = { it in existingLocal }, vaultNodeExists = { it in existingVault })
        assertTrue(ok.staleKeys.isEmpty())
        assertFalse(ok.hasStale)
        // key 解析
        assertTrue(StaleLibraryItems.isVaultKey("v:abc"))
        assertFalse(StaleLibraryItems.isVaultKey("f:/x"))
        assertEquals("/a/movie.mp4", StaleLibraryItems.localPathOf("f:/a/movie.mp4"))
        assertEquals("node1", StaleLibraryItems.vaultNodeIdOf("v:node1"))
    }

    // ---- 任务 3 长按加速状态纯逻辑 ----
    @Test fun longPressSpeedRules() {
        // 纯函数：按住取 max(原倍速, 2.0)，松开恢复原倍速；原倍速 >=2 时不降速、非提速
        assertEquals(2.0f, LongPressSpeed.speedWhilePressed(1.0f), 0.0001f)
        assertEquals(2.0f, LongPressSpeed.speedWhilePressed(0.5f), 0.0001f)
        assertEquals(3.0f, LongPressSpeed.speedWhilePressed(3.0f), 0.0001f)
        assertEquals(2.0f, LongPressSpeed.speedWhilePressed(2.0f), 0.0001f)
        assertEquals(1.5f, LongPressSpeed.speedAfterRelease(1.5f), 0.0001f)
        assertTrue(LongPressSpeed.isBoosting(1.0f))
        assertFalse(LongPressSpeed.isBoosting(3.0f))
        assertFalse(LongPressSpeed.isBoosting(2.0f))
        assertEquals(2.0f, LongPressSpeed.speedWhilePressed(Float.NaN), 0.0001f)
        // 控制器：按下加速、松开恢复；期间菜单改档以新档为原倍速（临时倍速不污染记忆档位）
        val c = LongPressSpeed.Controller(1.25f)
        assertEquals(1.25f, c.effectiveSpeed, 0.0001f)
        assertEquals(2.0f, c.onPress(), 0.0001f)
        assertTrue(c.pressed)
        // 按住期间改档到 3.0：新档成为原倍速，有效倍速取 max(3.0, 2.0)=3.0（不降速），松开仍为 3.0
        assertEquals(3.0f, c.onBaseSpeedChanged(3.0f), 0.0001f)
        assertEquals(3.0f, c.onRelease(), 0.0001f)
        assertFalse(c.pressed)
        assertEquals(3.0f, c.baseSpeed, 0.0001f)
        // 原倍速已 2.0：按下/松开均不改变
        val c2 = LongPressSpeed.Controller(2.0f)
        assertEquals(2.0f, c2.onPress(), 0.0001f)
        assertEquals(2.0f, c2.onRelease(), 0.0001f)
    }
}
