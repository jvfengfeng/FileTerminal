package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第181批：系统分区与特殊目录边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch181SpecialPathTest {

    @Test fun hiddenFileNameMatchesLocalRule() {
        // 点开头即隐藏，点与双点亦属隐藏；普通名与空与未知不隐藏
        assertTrue(FileListDisplayRules.isHiddenFileName(".config"))
        assertTrue(FileListDisplayRules.isHiddenFileName("."))
        assertTrue(FileListDisplayRules.isHiddenFileName(".."))
        assertFalse(FileListDisplayRules.isHiddenFileName("config.txt"))
        assertFalse(FileListDisplayRules.isHiddenFileName(""))
        assertFalse(FileListDisplayRules.isHiddenFileName(null))
    }

    @Test fun specialFileOpenGate() {
        // 仅其余类型拦截打开，常规文件与目录与链接放行
        assertTrue(FileListDisplayRules.shouldBlockOpen(true))
        assertFalse(FileListDisplayRules.shouldBlockOpen(false))
    }

    @Test fun normalizePathStringDotAndDotDot() {
        // 点段丢弃、双点抵消、绝对根不越根、相对保留前置双点、尾与重复斜杠折叠
        assertEquals("/a/c", FileListDisplayRules.normalizePathString("/a/b/../c"))
        assertEquals("/a/b", FileListDisplayRules.normalizePathString("/a/./b/"))
        assertEquals("/", FileListDisplayRules.normalizePathString("/../../"))
        assertEquals("/a", FileListDisplayRules.normalizePathString("//a//"))
        assertEquals("b", FileListDisplayRules.normalizePathString("a/../b"))
        assertEquals("../b", FileListDisplayRules.normalizePathString("../a/../b"))
        assertEquals("", FileListDisplayRules.normalizePathString("a/.."))
        assertEquals("", FileListDisplayRules.normalizePathString("."))
        assertEquals("/proc/self/status", FileListDisplayRules.normalizePathString("/proc/self/./status"))
    }
}
