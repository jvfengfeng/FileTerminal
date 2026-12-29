package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch227StorageGrantTest {

    @Test fun addStorageOnlyWhenPersisted() {
        assertTrue(StorageAccessRules.shouldAddStorage(true))
        assertFalse(StorageAccessRules.shouldAddStorage(false))
    }

    @Test fun persistFailedHintText() {
        assertEquals("授权保存失败，未添加该存储，请重新选择文件夹后重试", StorageAccessRules.persistFailedHint(null))
        assertEquals("授权保存失败，未添加该存储，请重新选择文件夹后重试", StorageAccessRules.persistFailedHint("  "))
        assertEquals("“SD卡”的授权保存失败，未添加该存储，请重新选择文件夹后重试", StorageAccessRules.persistFailedHint(" SD卡 "))
    }

    @Test fun releaseOnRemoveOnlyWhenPresent() {
        assertTrue(StorageAccessRules.shouldReleaseOnRemove(true))
        assertFalse(StorageAccessRules.shouldReleaseOnRemove(false))
    }

    @Test fun readOnlyGrantMatrix() {
        assertFalse(StorageAccessRules.isReadOnlyGrant(persistedPresent = false, writePermission = false))
        assertFalse(StorageAccessRules.isReadOnlyGrant(persistedPresent = false, writePermission = true))
        assertFalse(StorageAccessRules.isReadOnlyGrant(persistedPresent = true, writePermission = true))
        assertTrue(StorageAccessRules.isReadOnlyGrant(persistedPresent = true, writePermission = false))
    }
}
