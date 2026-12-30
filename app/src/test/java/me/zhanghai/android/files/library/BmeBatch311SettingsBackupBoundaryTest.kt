package me.zhanghai.android.files.library

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// 第311批：手工复算保险箱条目备份敏感字段剔除、设置已存值类型错位回退与标准目录多地址解析去重（引用 org.json 需 Robolectric）
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch311SettingsBackupBoundaryTest {

    @Test fun vaultCoverNeverExportedOrImported() {
        // 手工核算 toJson：v 条目恒不带 customCover；f 条目带原值。parse：v 条目带字段恒丢弃为 null，f 条目原样归一恢复
        val src = LibraryBackupData(
            listOf(
                MediaItem(key = "v:n1", type = "novel", title = "保险箱文件", addedAt = 1L, customCover = "cover_v__n1_jpg.jpg"),
                MediaItem(key = "f:/a.txt", type = "novel", title = "A", addedAt = 1L, customCover = "cover_f__a_txt.jpg")
            ),
            emptyList(), emptyList(), emptyMap()
        )
        val json = LibraryBackupJson.toJson(src, 1L)
        val root = JSONObject(json)
        val itemsArr = root.getJSONArray("items")
        assertFalse(itemsArr.getJSONObject(0).has("customCover"))
        assertEquals("cover_f__a_txt.jpg", itemsArr.getJSONObject(1).getString("customCover"))
        // 保险箱导出亦不带标题与备注与标签（第137与169批口径回归）
        assertFalse(itemsArr.getJSONObject(0).has("title"))
        // 外部构造备份中 v 条目擅带 customCover：解析后丢弃为 null
        val evil = JSONObject().put("app", "FileTerminal").put("backupVersion", 1)
            .put("items", JSONArray().put(JSONObject().put("key", "v:n1").put("type", "novel").put("customCover", "cover_x.jpg"))).toString()
        assertEquals(null, LibraryBackupJson.parse(evil).items[0].customCover)
    }

    @Test fun storedTypeMismatchFallbackManual() {
        // 手工核算类型名映射与不符回退：无键回退；类型名不一致回退；一致不回退；期望串本身大小写敏感精确比对
        assertEquals("string", me.zhanghai.android.files.settings.SettingValueRules.storedTypeNameOf("x"))
        assertEquals("int", me.zhanghai.android.files.settings.SettingValueRules.storedTypeNameOf(3))
        assertEquals("long", me.zhanghai.android.files.settings.SettingValueRules.storedTypeNameOf(3L))
        assertEquals("boolean", me.zhanghai.android.files.settings.SettingValueRules.storedTypeNameOf(true))
        assertEquals("null", me.zhanghai.android.files.settings.SettingValueRules.storedTypeNameOf(null))
        assertTrue(me.zhanghai.android.files.settings.SettingValueRules.shouldFallbackForStoredType(false, "string", "string"))
        assertTrue(me.zhanghai.android.files.settings.SettingValueRules.shouldFallbackForStoredType(true, "int", "string"))
        assertTrue(me.zhanghai.android.files.settings.SettingValueRules.shouldFallbackForStoredType(true, null, "string"))
        assertFalse(me.zhanghai.android.files.settings.SettingValueRules.shouldFallbackForStoredType(true, "string", "string"))
        assertFalse(me.zhanghai.android.files.settings.SettingValueRules.shouldFallbackForStoredType(true, "int", "int"))
        // 自动上锁档位坏值回退回归（第284批口径）：120 与 999 与负值与 1 秒均回默认 60 秒档
        assertEquals(60L, me.zhanghai.android.files.vault.VaultAutoLock.normalize(120L))
        assertEquals(60L, me.zhanghai.android.files.vault.VaultAutoLock.normalize(999L))
        assertEquals(60L, me.zhanghai.android.files.vault.VaultAutoLock.normalize(-30L))
        assertEquals(0L, me.zhanghai.android.files.vault.VaultAutoLock.normalize(0L))
    }

    @Test fun standardDirectoryParseDedupAndTrimManual() {
        // 手工核算 parse：同键同路径重复行只留首条；键带尾随空格归一同键；路径行尾回车剥离；既有跳过坏行口径不变
        val m = me.zhanghai.android.files.navigation.StandardDirectoryPaths.parse("DCIM\t/sdcard/DCIM\nDCIM\t/sdcard/DCIM\nDCIM \t/sdcard/DCIM2\r\nDownload\t/sdcard/Download\nNoTab")
        assertEquals(listOf("/sdcard/DCIM", "/sdcard/DCIM2"), m["DCIM"])
        assertEquals(listOf("/sdcard/Download"), m["Download"])
        assertEquals(2, m.size)
        assertEquals(listOf("DCIM", "Download"), m.keys.toList())
    }
}
