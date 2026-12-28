package me.zhanghai.android.files.filelist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第146批：粘贴前预检纯逻辑单测（断言手工推导，布尔/字符串入参复算，不起 Provider）。
 *  isLocalSourceMissing(isLinux,exists)=isLinux && !exists：本地缺失 true、本地存在 false、非本地缺失 false（放行）。
 *  isCutPasteIntoSameDirectory(sourceParentPath,parentIsLinux,targetDirectoryPath)：父非 null 且为本地且字符串精确相等才 true；
 *  null 父、非本地父、不同路径、子目录路径均 false。CI #257：改纯字符串入参避开 java8.nio 默认 Provider，
 *  本测不再依赖 Paths/Robolectric（生产侧调用方以 Path.toString() 传入同一文本，相等性不变）。 */
class BmeBatch146PastePrecheckTest {

    @Test fun localMissingSourceDetected() {
        // 手工复算：true && !false=true；true && !true=false；false && !false=false（非本地放行）
        assertTrue(PastePrecheck.isLocalSourceMissing(true, false))
        assertTrue(PastePrecheck.isLocalSourceMissing(isLinuxPath = true, exists = false))
        assertFalse(PastePrecheck.isLocalSourceMissing(true, true))
        assertFalse(PastePrecheck.isLocalSourceMissing(false, false))
        assertFalse(PastePrecheck.isLocalSourceMissing(isLinuxPath = false, exists = true))
    }

    @Test fun cutIntoSameDirectoryDetected() {
        val parent = "/sdcard/Download"
        val target = "/sdcard/Download"
        val other = "/sdcard/Pictures"
        val sub = "/sdcard/Download/sub"
        // 手工复算：非 null + 本地 + 字符串精确相等 → true；目标不同/子目录 → false；父为 null → false；父非本地 → false
        assertTrue(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, target))
        assertTrue(PastePrecheck.isCutPasteIntoSameDirectory(sourceParentPath = parent, parentIsLinux = true, targetDirectoryPath = target))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, other))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, sub))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(null, true, target))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, false, target))
    }
}
