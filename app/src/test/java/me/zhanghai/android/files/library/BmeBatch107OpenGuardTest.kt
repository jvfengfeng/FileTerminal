package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch107OpenGuardTest {

    @Test fun vaultLockedBeatsMissing() {
        // 保险箱锁定态（含媒体库/最近入口点 v: 条目）：优先提示解锁，不查节点
        assertEquals(LibraryOpenGuard.Reason.VAULT_LOCKED, LibraryOpenGuard.reason("v:n1", false, false, false))
        assertEquals(LibraryOpenGuard.Reason.VAULT_LOCKED, LibraryOpenGuard.reason("v:n1", false, true, false))
        assertEquals("保险箱已上锁，请先解锁后再打开", LibraryOpenGuard.message(LibraryOpenGuard.Reason.VAULT_LOCKED))
    }

    @Test fun vaultMissingAndPresent() {
        assertEquals(LibraryOpenGuard.Reason.VAULT_NODE_MISSING, LibraryOpenGuard.reason("v:n1", true, false, false))
        assertEquals(LibraryOpenGuard.Reason.NONE, LibraryOpenGuard.reason("v:n1", true, true, false))
        assertEquals("该条目已不在保险箱中，可能已被删除", LibraryOpenGuard.message(LibraryOpenGuard.Reason.VAULT_NODE_MISSING))
    }

    @Test fun localMissing() {
        // 本地源文件已删/外部存储卸载：入口拦截，不再启动阅读器
        assertEquals(LibraryOpenGuard.Reason.LOCAL_FILE_MISSING, LibraryOpenGuard.reason("f:/sdcard/a.txt", true, false, false))
        assertEquals(LibraryOpenGuard.Reason.NONE, LibraryOpenGuard.reason("f:/sdcard/a.txt", true, false, true))
        assertEquals("源文件不存在，可能已被移动或删除", LibraryOpenGuard.message(LibraryOpenGuard.Reason.LOCAL_FILE_MISSING))
        assertEquals("", LibraryOpenGuard.message(LibraryOpenGuard.Reason.NONE))
    }
}
