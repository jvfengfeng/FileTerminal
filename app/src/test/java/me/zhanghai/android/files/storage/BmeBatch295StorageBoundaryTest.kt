package me.zhanghai.android.files.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch295StorageBoundaryTest {

    @Test fun lostGrantSummaryCounts() {
        // 手工核算：无失效返空串；单项显名称；多项显首名加等项数；计数越界钳制
        assertEquals(3, StorageAccessRules.MAX_LOST_GRANT_NAMES)
        assertEquals("", StorageAccessRules.lostGrantSummary(3, emptyList()))
        assertEquals("", StorageAccessRules.lostGrantSummary(3, null))
        assertEquals("“相册”的授权已失效，请重新授权后使用", StorageAccessRules.lostGrantSummary(3, listOf("相册")))
        assertEquals("“相册”等 3 项授权已失效，请重新授权后使用", StorageAccessRules.lostGrantSummary(5, listOf("相册", "音乐", "文档")))
        assertEquals(2, StorageAccessRules.lostGrantCount(2, 5))
        assertEquals(0, StorageAccessRules.lostGrantCount(0, 1))
    }

    @Test fun accessAndVolumeRegression() {
        // 既有口径回归：提示节流、授权失效判定、部分媒体与卷挂载判定
        assertEquals(1, StorageAccessRules.MAX_PROMPTS_PER_SESSION)
        assertEquals(true, StorageAccessRules.isGrantLost(true, false))
        assertEquals(false, StorageAccessRules.isGrantLost(true, true))
        assertEquals(true, StorageAccessRules.isPartialMedia(1, 3))
        assertEquals(true, StorageVolumeRules.isOnMountedVolume("/storage/abcd/DCIM", listOf("/storage/abcd")))
        assertEquals(false, StorageVolumeRules.isOnMountedVolume("/storage/abcd/DCIM", listOf("/storage/emulated")))
        assertEquals(false, StorageVolumeRules.isVaultPrivatePath("/storage/emulated/0/x", "/data/data/com.files.explorer/files/vault"))
    }
}
