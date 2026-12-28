package me.zhanghai.android.files.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第148批：分享/外部打开授权面纯逻辑单测（断言手工推导）。
 *  shouldGrantWrite：仅编辑意图 true、查看 false；isWildcardMimeType：精确星号/星号（大小写/首尾空白归一）true，
 *  强类型 image/png、通配 image/星号 均 false。纯逻辑无需 Robolectric/Paths。 */
class BmeBatch148ShareAccessTest {

    @Test fun writeGrantOnlyForEdit() {
        // 手工复算：ACTION_EDIT → true；ACTION_VIEW → false（查看只读，与 createViewIntent 默认一致）
        assertTrue(ShareAccessRules.shouldGrantWrite(true))
        assertFalse(ShareAccessRules.shouldGrantWrite(false))
        assertTrue(ShareAccessRules.shouldGrantWrite(actionIsEdit = true))
        assertFalse(ShareAccessRules.shouldGrantWrite(actionIsEdit = false))
    }

    @Test fun wildcardMimeTypeDetected() {
        // 手工复算：星号/星号精确（含大小写/空白归一）→ true；image/png、星号尾通配、空串 → false
        assertTrue(ShareAccessRules.isWildcardMimeType("*/*"))
        assertTrue(ShareAccessRules.isWildcardMimeType(" */* "))
        assertFalse(ShareAccessRules.isWildcardMimeType("image/png"))
        assertFalse(ShareAccessRules.isWildcardMimeType("image/*"))
        assertFalse(ShareAccessRules.isWildcardMimeType(""))
        assertFalse(ShareAccessRules.isWildcardMimeType("text/plain"))
    }
}
