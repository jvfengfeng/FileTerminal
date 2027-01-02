package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.storage.StorageVolumeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第552批：导航抽屉界面 UI 复查纯逻辑（手工核算）。
// 1) rowContentDescription552：抽屉行完整读屏——标题/副行完整原值（不走可见尾截）、选中词同源、卷名与副行同值不双报。
// 既有口径回归：248 同卷去重与标准多地址标题、342 抽屉书签失效后缀保全、439 导航根选中判定、340 存储副行容量钳制。
class BmeBatch552DrawerUiTest {

    @Test fun rowContentDescription552() {
        // 手工核算：标题，副行（各自 trim），选中后加「，当前选中」
        assertEquals("设备存储，剩余 12.3 GB / 共 64.0 GB", NavigationItem.rowContentDescription552Pure("设备存储", "剩余 12.3 GB / 共 64.0 GB", false))
        assertEquals("设备存储，剩余 12.3 GB / 共 64.0 GB，当前选中", NavigationItem.rowContentDescription552Pure("  设备存储  ", "  剩余 12.3 GB / 共 64.0 GB  ", true))
        // 仅标题（无副行）与仅副行
        assertEquals("相片", NavigationItem.rowContentDescription552Pure("相片", null, false))
        assertEquals("相片，当前选中", NavigationItem.rowContentDescription552Pure("相片", null, true))
        assertEquals("剩余 1.0 GB", NavigationItem.rowContentDescription552Pure(null, "剩余 1.0 GB", false))
        assertEquals("", NavigationItem.rowContentDescription552Pure(null, null, false))
        assertEquals("当前选中", NavigationItem.rowContentDescription552Pure(null, null, true))
        // 卷名与副行同值（StorageVolumeItem 的 getName==getTitle，副行(getStorageSubtitle) 与标题卷描述不一致时才拼；
        // 若调用方把卷名误作副行传入同值，只回一份不双报）
        assertEquals("SD卡", NavigationItem.rowContentDescription552Pure("SD卡", "SD卡", false))
        assertEquals("SD卡，剩余 2.0 GB / 共 32.0 GB", NavigationItem.rowContentDescription552Pure("SD卡", "剩余 2.0 GB / 共 32.0 GB", false))
        // 长值不截断：完整路径副行原样（视觉单行尾截不变，读屏回全文）
        val longSub = "/storage/emulated/0/Android/data/com.example/long/path/very/deep/directory"
        assertTrue(longSub.length > 40)
        assertEquals("SD卡，" + longSub, NavigationItem.rowContentDescription552Pure("SD卡", longSub, false))
        // 选中词仅 checked=true 时出现（与背景高亮同源，不误报）
        assertFalse(NavigationItem.rowContentDescription552Pure("相片", null, false).contains("当前选中"))
    }

    @Test fun regression248_342_439_340() {
        // 248：标准目录多地址标题（首地址只名、同名尾段只名一份、异名长尾段12字截尾）不变
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", "DCIM", 0))
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", "相片", 1))
        assertEquals("相片 · Camera", BookmarkEntryRules.standardAddressTitle("相片", "Camera", 1))
        assertEquals("相片 · abcdefghijk…", BookmarkEntryRules.standardAddressTitle("相片", "abcdefghijklmnop", 1))
        assertEquals("相片", BookmarkEntryRules.standardAddressTitle("相片", null, 1))
        // 248：同卷去重键/保留标记口径（存储区按卷路径保留首次、意图入口 null 恒保留）不变
        val flags = StorageVolumeRules.dedupKeepFlags(listOf("/a", "/a", null, "/b"))
        assertEquals(listOf(true, false, true, true), flags)
        // 342：抽屉书签失效后缀恒完整保留（总长24）、有效长名截尾省略号不变
        val deadLong = BookmarkEntryRules.drawerBookmarkTitle342("a".repeat(30), false)
        assertEquals(24, deadLong.length)
        assertTrue(deadLong.endsWith("（已失效）"))
        assertEquals("我的相片（已失效）", BookmarkEntryRules.drawerBookmarkTitle342("我的相片", false))
        assertEquals("短名", BookmarkEntryRules.drawerBookmarkTitle342("短名", true))
        // 439：导航根在子目录下亦选中、非根仅精确相等、根为 / 时子路径不误亮不变
        assertTrue(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM", "/storage/emulated/0", true))
        assertFalse(StorageVolumeRules.navRootChecked439("/storage/emulated/0/DCIM", "/storage/emulated/0", false))
        assertTrue(StorageVolumeRules.navRootChecked439("/a", "/a", false))
        assertFalse(StorageVolumeRules.navRootChecked439("/a/b", "/", true))
        assertFalse(StorageVolumeRules.navRootChecked439(null, "/a", true))
        // 340：存储副行容量钳制（可用不越总量、总量非正回 null 隐藏副行）不变——552 读屏只拼已算副行文本
        assertEquals(1000L to 400L, StorageVolumeRules.subtitleCapacity342(1000L, 400L))
        assertEquals(1000L to 1000L, StorageVolumeRules.subtitleCapacity342(1000L, 1500L))
        assertEquals(null, StorageVolumeRules.subtitleCapacity342(0L, 0L))
        assertEquals(null, StorageVolumeRules.subtitleCapacity342(-5L, 10L))
    }
}
