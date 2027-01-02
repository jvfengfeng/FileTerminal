package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第518批：视频播放器字幕与音轨选择弹窗纯逻辑（手工核算）。
// 1) 轨道行长名中段省略：内容区上限 24 字（首 11 + … + 尾 12），行首勾外加不计入，短名与 366 逐字一致。
// 2) 选轨中央反馈走行首勾同源：hint 与菜单行同口径，不再走 329 后缀勾。
// 既有口径回归：329 后缀勾原函数、366 行首勾与来源后缀、385 关闭行、431 轨道钮提示、366 菜单互斥。
class BmeBatch518PlayerTrackDialogUiTest {

    private fun track(selected: Boolean, language: String = "zh", label: String = "", kind: Int = MediaTracks.KIND_AUDIO, external: Boolean = false, roleFlags: Int = 0, channelCount: Int = 2) =
        MediaTracks.TrackInfo(kind = kind, groupIndex = 0, trackIndex = 0, language = language, label = label, roleFlags = roleFlags, channelCount = channelCount, sampleMimeType = "", isExternal = external, isSelected = selected, isSupported = true)

    @Test fun menuText518ShortUnchanged() {
        // 短名原样与 366 逐字一致（勾行首 / 未选无勾 / 内嵌来源后缀）
        assertEquals("✓ 音轨 zh · 双声道", MediaTracks.menuText518(track(true), 0, true))
        assertEquals("音轨 zh · 双声道", MediaTracks.menuText518(track(false), 0, false))
        assertEquals("✓ 字幕轨 zh · 内嵌", MediaTracks.menuText518(track(true, kind = MediaTracks.KIND_TEXT), 0, true))
        assertEquals(MediaTracks.menuText366(track(true), 0, true), MediaTracks.menuText518(track(true), 0, true))
        assertEquals(MediaTracks.menuText366(track(false), 0, false), MediaTracks.menuText518(track(false), 0, false))
        // 恰 24 字内容区不截（音轨 zh · 双声道 · 强制 共 16 字，未选原样）
        assertEquals("音轨 zh · 双声道 · 强制", MediaTracks.menuText518(track(false, roleFlags = MediaTracks.ROLE_FORCED), 0, false))
    }

    @Test fun menuText518LongMiddleEllipsis() {
        // 长音轨：描述 音轨 zh-Hans-CN-longlanguage · DirectorCommentaryVersion · 强制 · 6 声道（66 字）
        // 内容截首 11（音轨 zh-Hans-）+ … + 尾 12（· 强制 · 6 声道）共 24，勾在首不计入
        val longAudio = track(true, language = "zh-Hans-CN-longlanguage", label = "DirectorCommentaryVersion", roleFlags = MediaTracks.ROLE_FORCED, channelCount = 6)
        val capped = MediaTracks.menuText518(longAudio, 0, true)
        assertEquals("✓ 音轨 zh-Hans-… · 强制 · 6 声道", capped)
        assertTrue(capped.startsWith("✓ "))
        assertEquals(26, capped.length)
        assertTrue(capped.contains("6 声道"))
        assertTrue(capped.contains("强制"))
        // 未选长行同样中段省略、无勾、总长 24
        val uncapped = MediaTracks.menuText518(longAudio, 0, false)
        assertEquals("音轨 zh-Hans-… · 强制 · 6 声道", uncapped)
        assertEquals(24, uncapped.length)
        assertFalse(uncapped.startsWith("✓"))
        // 长内嵌字幕：字幕轨 zh-Hans-longlonglong · 内嵌（29 字）→ 首 11 + … + 尾 12
        val longText = track(false, language = "zh-Hans-longlonglong", kind = MediaTracks.KIND_TEXT)
        assertEquals("字幕轨 zh-Hans…onglong · 内嵌", MediaTracks.menuText518(longText, 0, false))
    }

    @Test fun selectionHint518LeadingCheck() {
        // 选轨反馈：勾恒行首、与菜单已选行同源（trackIndex 作 fallback 与菜单行同值时逐字一致）
        val t = track(true)
        assertEquals("✓ 音轨 zh · 双声道", MediaTracks.selectionHint518(t.copy(trackIndex = 0)))
        assertEquals(MediaTracks.menuText518(t.copy(trackIndex = 0), 0, true), MediaTracks.selectionHint518(t.copy(trackIndex = 0)))
        // 长名反馈勾可见且含尾部声道（不再是 329 后缀勾尾随长名被截）
        val longAudio = track(true, language = "zh-Hans-CN-longlanguage", label = "DirectorCommentaryVersion", channelCount = 6)
        val hint = MediaTracks.selectionHint518(longAudio)
        assertTrue(hint.startsWith("✓ "))
        assertTrue(hint.endsWith("6 声道"))
        assertFalse(hint == MediaTracks.menuItemText(longAudio, 0))
    }

    @Test fun regression329_366_385_431() {
        // 329 旧口径原函数保留：后缀勾文案逐字不变（仅不再供选轨反馈）
        assertEquals("音轨 zh · 双声道  ✓", MediaTracks.menuItemText(track(true), 0))
        // 366 行首勾与互斥不变
        assertEquals("✓ 音轨 zh · 双声道", MediaTracks.menuText366(track(true), 0, true))
        assertTrue(PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_TRACK366, PlayerControlLayout.MENU_TRACK366))
        assertFalse(PlayerControlLayout.isMenuExpanded366(PlayerControlLayout.MENU_TRACK366, PlayerControlLayout.MENU_SPEED366))
        // 385 关闭行与 431 钮提示不变
        assertEquals("✓ 关闭字幕", MediaTracks.closeMenuText385(SubtitleSourceMode.MODE_NONE))
        assertEquals("音轨 zh", MediaTracks.trackButtonHint431(listOf(track(true)), SubtitleSourceMode.MODE_NONE))
        assertEquals("轨道", MediaTracks.trackButtonHint431(emptyList(), SubtitleSourceMode.MODE_NONE))
        assertEquals("已选中", MediaTracks.trackMenuStateDescription385(true))
    }
}