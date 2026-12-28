package me.zhanghai.android.files.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第178批：分享拾取回传授权纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch178SharePickGrantTest {

    @Test fun writeAndPersistableOnlyWhenWritablePick() {
        // 只读拾取：均不授写不授持久；可写拾取：均授（与第148批查看授写口径同源）
        assertFalse(ShareAccessRules.shouldGrantWriteOnPick(true))
        assertFalse(ShareAccessRules.shouldGrantPersistableOnPick(true))
        assertTrue(ShareAccessRules.shouldGrantWriteOnPick(false))
        assertTrue(ShareAccessRules.shouldGrantPersistableOnPick(false))
    }

    @Test fun prefixOnlyForDirectoryPick() {
        assertTrue(ShareAccessRules.shouldGrantPrefixOnPick(true))
        assertFalse(ShareAccessRules.shouldGrantPrefixOnPick(false))
    }

    @Test fun pickGrantMatrix() {
        // 四格复算：只读文件拾取（读）、只读目录拾取（读加前缀）、可写文件拾取（读加写加持久）、可写目录拾取（全授）
        fun grants(readOnly: Boolean, dir: Boolean): Triple<Boolean, Boolean, Boolean> = Triple(
            ShareAccessRules.shouldGrantWriteOnPick(readOnly),
            ShareAccessRules.shouldGrantPersistableOnPick(readOnly),
            ShareAccessRules.shouldGrantPrefixOnPick(dir)
        )
        assertTrue(grants(true, false) == Triple(false, false, false))
        assertTrue(grants(true, true) == Triple(false, false, true))
        assertTrue(grants(false, false) == Triple(true, true, false))
        assertTrue(grants(false, true) == Triple(true, true, true))
    }
}
