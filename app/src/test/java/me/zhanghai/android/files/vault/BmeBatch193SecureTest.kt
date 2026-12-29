package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第193批：弹窗防截屏口径纯逻辑（SecureDialogRules），与各对话框接线一致。 */
class BmeBatch193SecureTest {

    @Test fun scopeConstantMatchesMediaTypes() {
        // 手工对账：vault 包常量与 core MediaTypes 真源一致（keyScope 以 v 前缀判定，作用域串恒为 vault）
        assertEquals("vault", SecureDialogRules.MediaLibrarySCOPE_VAULT)
    }

    @Test fun secureDecisionByScope() {
        // 手工核算：分组按条目作用域、批量按媒体库作用域，保险箱为 vault 才补防护，本地与异值不补。
        assertTrue(SecureDialogRules.shouldSecureVaultDialog())
        assertTrue(SecureDialogRules.shouldSecureGroupDialog("vault"))
        assertFalse(SecureDialogRules.shouldSecureGroupDialog("local"))
        assertFalse(SecureDialogRules.shouldSecureGroupDialog(""))
        assertTrue(SecureDialogRules.shouldSecureScopedDialog("vault"))
        assertFalse(SecureDialogRules.shouldSecureScopedDialog("local"))
        assertFalse(SecureDialogRules.shouldSecureScopedDialog("Vault"))
    }
}
