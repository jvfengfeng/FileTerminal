package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch271LargeFontTruncationTest {

    @Test fun issueLineSingleLine() {
        val missing = VaultIntegrity.Issue("a.txt", VaultIntegrity.Kind.BLOB_MISSING)
        assertEquals("· a.txt：加密数据缺失", VaultIntegrity.issueLine(missing))
        val orphan = VaultIntegrity.Issue("孤儿.bin", VaultIntegrity.Kind.ORPHAN_NODE)
        assertEquals("· 孤儿.bin：孤儿节点（父引用缺失）", VaultIntegrity.issueLine(orphan))
        val mismatch = VaultIntegrity.Issue("x", VaultIntegrity.Kind.SIZE_MISMATCH)
        assertEquals("· x：大小不一致", VaultIntegrity.issueLine(mismatch))
    }

    @Test fun issueOfStillMapsKinds() {
        assertEquals(VaultIntegrity.Kind.DECRYPT_FAILED, VaultIntegrity.issueOf("坏.dat", VaultIntegrity.FileOutcome.DecryptFailed)?.kind)
        assertEquals("· 坏.dat：解密失败（数据损坏）", VaultIntegrity.issueLine(VaultIntegrity.issueOf("坏.dat", VaultIntegrity.FileOutcome.DecryptFailed)!!))
    }
}
