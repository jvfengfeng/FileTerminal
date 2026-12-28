package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch108ConsistencyTest {

    @Test fun groupKeysDedupKeepsFirstOrder() {
        assertEquals(listOf("f:a", "f:b", "v:n1"), GroupItemKeys.deduped(listOf("f:a", "f:b", "f:a", "v:n1", "f:b")))
        assertEquals(emptyList<String>(), GroupItemKeys.deduped(emptyList()))
        assertEquals(listOf("f:a"), GroupItemKeys.deduped(listOf("", "f:a", "")))
    }

    @Test fun staleDetectDedupsAndSkipsLockedVault() {
        // 重复 key 只检一次；锁定态保险箱条目不判定失效（不泄露）
        val exists = setOf("/a.txt")
        val d = StaleLibraryItems.detect(listOf("f:/a.txt", "f:/a.txt", "f:/gone.txt", "v:n1"), vaultUnlocked = false, localExists = { it in exists }, vaultNodeExists = { false })
        assertEquals(listOf("f:/gone.txt"), d.staleKeys)
        assertEquals(2, d.checkedLocalCount)
        assertEquals(0, d.checkedVaultCount)
    }

    @Test fun staleVaultUnlockedMissingNode() {
        val d = StaleLibraryItems.detect(listOf("v:n1", "v:n2"), vaultUnlocked = true, localExists = { true }, vaultNodeExists = { it == "n1" })
        assertEquals(listOf("v:n2"), d.staleKeys)
        assertEquals(2, d.checkedVaultCount)
        assertEquals(0, d.checkedLocalCount)
    }
}
