package me.zhanghai.android.files.filelist

import java8.nio.file.Paths
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第146批：粘贴前预检纯逻辑单测（断言手工推导，布尔入参复算，不起 Provider）。
 *  isLocalSourceMissing(isLinux,exists)=isLinux && !exists：本地缺失 true、本地存在 false、非本地缺失 false（放行）。
 *  isCutPasteIntoSameDirectory：父非 null 且为本地且与目标精确相等才 true；null 父、非本地父、不同目标、子目录目标均 false。 
 *  Paths.get 仅用于父/目标相等性比较（java8 Path equals 按路径串，与文件系统是否注册无关）。纯逻辑无需 Robolectric。 */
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
        val parent = Paths.get("/sdcard/Download")
        val target = Paths.get("/sdcard/Download")
        val other = Paths.get("/sdcard/Pictures")
        val sub = Paths.get("/sdcard/Download/sub")
        // 手工复算：非 null + 本地 + 精确相等 → true；目标不同/子目录 → false；父为 null → false；父非本地 → false
        assertTrue(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, target))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, other))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, true, sub))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(null, true, target))
        assertFalse(PastePrecheck.isCutPasteIntoSameDirectory(parent, false, target))
    }
}
