package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第179批：存储卷挂载边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch179VolumeRulesTest {

    @Test fun normalizeAndSameVolume() {
        // 归一：去空白、统一斜杠、去尾斜杠、转小写；根目录单斜杠保留
        assertEquals("/storage/emulated/0", StorageVolumeRules.normalizePath("  /Storage/Emulated/0/  "))
        assertEquals("/storage/emulated/0", StorageVolumeRules.normalizePath("/storage\\emulated\\0"))
        assertEquals("/", StorageVolumeRules.normalizePath("/"))
        assertEquals("", StorageVolumeRules.normalizePath("   "))
        assertTrue(StorageVolumeRules.isSameVolume("/storage/1AB2-3CD4", "/STORAGE/1ab2-3cd4/"))
        assertFalse(StorageVolumeRules.isSameVolume("/storage/a", "/storage/b"))
        assertFalse(StorageVolumeRules.isSameVolume("", "/storage/a"))
    }

    @Test fun dedupVolumePathsKeepFirst() {
        val input = listOf("/storage/sdcard1", "/STORAGE/SDCARD1/", "/storage/emulated/0", "  ", "/storage/sdcard1")
        assertEquals(listOf("/storage/sdcard1", "/storage/emulated/0"), StorageVolumeRules.dedupVolumePaths(input))
        assertTrue(StorageVolumeRules.dedupVolumePaths(emptyList()).isEmpty())
        assertTrue(StorageVolumeRules.dedupVolumePaths(listOf("", "  ")).isEmpty())
    }

    @Test fun onMountedVolumeAndRootOf() {
        val roots = listOf("/storage/emulated/0", "/storage/1AB2-3CD4")
        assertTrue(StorageVolumeRules.isOnMountedVolume("/storage/1AB2-3CD4/DCIM/a.jpg", roots))
        assertTrue(StorageVolumeRules.isOnMountedVolume("/storage/emulated/0", roots))
        assertFalse(StorageVolumeRules.isOnMountedVolume("/storage/9ZZ9/DCIM/a.jpg", roots))
        assertFalse(StorageVolumeRules.isOnMountedVolume("/storage/1AB2-3CD4DCIM/a.jpg", roots))
        assertFalse(StorageVolumeRules.isOnMountedVolume("/storage/1AB2-3CD4/a.jpg", emptyList()))
        assertEquals("/storage/1ab2-3cd4", StorageVolumeRules.volumeRootOf("/storage/1AB2-3CD4/DCIM/a.jpg", roots))
        assertNull(StorageVolumeRules.volumeRootOf("/data/other/a.jpg", roots))
        assertTrue(StorageVolumeRules.isNavigableVolumeRoot("/storage/sdcard1"))
        assertFalse(StorageVolumeRules.isNavigableVolumeRoot("  "))
    }

    @Test fun capacityClamp() {
        // 负归零、可用不超总量、0 总量未知
        assertEquals(Pair(1000L, 400L), StorageVolumeRules.clampCapacity(1000L, 400L))
        assertEquals(Pair(1000L, 1000L), StorageVolumeRules.clampCapacity(1000L, 5000L))
        assertEquals(Pair(0L, 0L), StorageVolumeRules.clampCapacity(0L, 300L))
        assertEquals(Pair(0L, 0L), StorageVolumeRules.clampCapacity(-100L, -50L))
        assertEquals(Pair(2000L, 0L), StorageVolumeRules.clampCapacity(2000L, -1L))
    }

    @Test fun vaultPrivatePathUnaffectedByVolumes() {
        val vaultDir = "/data/user/0/com.files.explorer/files/vault"
        assertTrue(StorageVolumeRules.isVaultPrivatePath("$vaultDir/index.bin", vaultDir))
        assertTrue(StorageVolumeRules.isVaultPrivatePath(vaultDir, vaultDir))
        assertFalse(StorageVolumeRules.isVaultPrivatePath("/storage/sdcard1/vault/index.bin", vaultDir))
        assertFalse(StorageVolumeRules.isVaultPrivatePath("$vaultDir", ""))
    }
}
