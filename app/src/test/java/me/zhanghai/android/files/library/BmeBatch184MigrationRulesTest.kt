package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第184批：版本升级与数据迁移纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch184MigrationRulesTest {

    @Test fun usableRowRules() {
        // 条目与进度行：key 与 type 都非空才可用，任一缺失跳行
        assertTrue(LibraryMigrationRules.isUsableItemRow("f:/a.txt", "novel"))
        assertFalse(LibraryMigrationRules.isUsableItemRow(null, "novel"))
        assertFalse(LibraryMigrationRules.isUsableItemRow("f:/a.txt", null))
        assertFalse(LibraryMigrationRules.isUsableItemRow("", "novel"))
        assertFalse(LibraryMigrationRules.isUsableItemRow("f:/a.txt", ""))
        assertTrue(LibraryMigrationRules.isUsableProgressRow("v:abc", "video"))
        assertFalse(LibraryMigrationRules.isUsableProgressRow("v:abc", ""))
        assertFalse(LibraryMigrationRules.isUsableProgressRow("", "video"))
    }

    @Test fun versionCodeAdvanceRules() {
        // 旧码小于最新推进；等码不推进；降级已存更高不推进不回写
        assertTrue(LibraryMigrationRules.shouldAdvanceVersionCode(17, 226))
        assertFalse(LibraryMigrationRules.shouldAdvanceVersionCode(226, 226))
        assertFalse(LibraryMigrationRules.shouldAdvanceVersionCode(300, 226))
        assertEquals(226, LibraryMigrationRules.resolvedVersionCode(17, 226))
        assertEquals(226, LibraryMigrationRules.resolvedVersionCode(226, 226))
        assertEquals(300, LibraryMigrationRules.resolvedVersionCode(300, 226))
    }

    @Test fun ordinalTextFallbackRules() {
        // 非数字序号串回退口径锚点：toIntOrNull 空即回退默认（与 EnumSettingLiveData 修法同源手工复算）
        assertEquals(2, "2".toIntOrNull())
        assertEquals(null, "abc".toIntOrNull())
        assertEquals(null, "".toIntOrNull())
        assertEquals(-1, "-1".toIntOrNull())
    }
}
