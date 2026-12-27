package me.zhanghai.android.files.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch93TrashUsableTest {

    private val now = 1_700_000_000_000L

    private fun entry(dir: Boolean = false) = TrashRules.Entry(
        id = "id1", name = "a.txt", originalPath = "/sdcard/a.txt",
        deletedAt = now, size = 12L, isDirectory = dir
    )

    @Test fun usable() {
        // 手工：存在的同类 payload 可用；缺失不可用；类型不符（文件条目对应目录 payload）不可用。
        assertTrue(TrashRules.isUsable(entry(dir = false), payloadExists = true, payloadIsDirectory = false))
        assertTrue(TrashRules.isUsable(entry(dir = true), payloadExists = true, payloadIsDirectory = true))
        assertFalse(TrashRules.isUsable(entry(dir = false), payloadExists = false, payloadIsDirectory = false))
        assertFalse(TrashRules.isUsable(entry(dir = true), payloadExists = false, payloadIsDirectory = false))
        // 半成品条目（复制中断残缺 payload 存在但类型/存在已可用判定不可靠）由 TrashFileJob 失败清理兜底，
        // purge 入口再以 isUsable 过滤类型不符条目：条目为文件、payload 为目录 -> 不可用需清理。
        assertFalse(TrashRules.isUsable(entry(dir = false), payloadExists = true, payloadIsDirectory = true))
        assertFalse(TrashRules.isUsable(entry(dir = true), payloadExists = true, payloadIsDirectory = false))
    }
}
