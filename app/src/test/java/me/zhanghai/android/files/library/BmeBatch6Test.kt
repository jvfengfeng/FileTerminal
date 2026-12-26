package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.media.CoverCacheKeys
import me.zhanghai.android.files.ui.reader.AutoScrollSettings
import me.zhanghai.android.files.ui.reader.OutlineNode
import me.zhanghai.android.files.ui.reader.PdfOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch6Test {

    // ---- 任务1 小说自动滚动速度档位纯逻辑 ----
    @Test fun autoScrollNormalizeAndDefaults() {
        assertEquals(AutoScrollSettings.DEFAULT_SPEED_PX_PER_SEC, AutoScrollSettings.normalize(0))
        assertEquals(AutoScrollSettings.DEFAULT_SPEED_PX_PER_SEC, AutoScrollSettings.normalize(-5))
        assertEquals(AutoScrollSettings.MIN_SPEED_PX_PER_SEC, AutoScrollSettings.normalize(1))
        assertEquals(AutoScrollSettings.MAX_SPEED_PX_PER_SEC, AutoScrollSettings.normalize(9999))
        assertEquals(60, AutoScrollSettings.normalize(60))
        assertEquals(AutoScrollSettings.DEFAULT_SPEED_PX_PER_SEC, AutoScrollSettings.restoreSpeed(0))
    }

    @Test fun autoScrollRestoreToNearestGrade() {
        assertEquals(20, AutoScrollSettings.restoreSpeed(10))
        assertEquals(20, AutoScrollSettings.restoreSpeed(25))
        assertEquals(40, AutoScrollSettings.restoreSpeed(31))
        assertEquals(60, AutoScrollSettings.restoreSpeed(70))
        assertEquals(300, AutoScrollSettings.restoreSpeed(9999))
        for (g in AutoScrollSettings.SPEEDS_PX_PER_SEC) {
            assertTrue(AutoScrollSettings.isValidSpeed(g))
            assertEquals(g, AutoScrollSettings.restoreSpeed(g))
        }
        assertFalse(AutoScrollSettings.isValidSpeed(61))
        assertEquals("auto_scroll_enabled", AutoScrollSettings.PREF_ENABLED)
        assertEquals("auto_scroll_speed", AutoScrollSettings.PREF_SPEED)
    }

    @Test fun autoScrollStepAtLeastOne() {
        assertTrue(AutoScrollSettings.stepPxPerFrame(AutoScrollSettings.MIN_SPEED_PX_PER_SEC) >= 1)
        assertEquals(1, AutoScrollSettings.stepPxPerFrame(60))
        assertEquals(2, AutoScrollSettings.stepPxPerFrame(120))
    }

    // ---- 任务2 封面缓存键纯逻辑 ----
    @Test fun coverKeysCustomPreservedOnRefresh() {
        val key = "f:/sdcard/a.zip"
        val type = "manga"
        val auto = CoverCacheKeys.autoKey(key, type)
        val custom = CoverCacheKeys.customKey(key, type)
        assertEquals("manga|f:/sdcard/a.zip", auto)
        assertEquals(auto + "|custom", custom)
        // 刷新只失效自动封面键，不含自定义键
        assertEquals(listOf(auto), CoverCacheKeys.keysToInvalidateOnRefresh(key, type))
        assertTrue(CoverCacheKeys.isCustomKey(custom, key, type))
        assertFalse(CoverCacheKeys.isCustomKey(auto, key, type))
        // 保险箱与本地不同键
        val vaultKey = "v:node-1"
        assertEquals("video|v:node-1", CoverCacheKeys.autoKey(vaultKey, "video"))
        assertTrue(CoverCacheKeys.isVaultKey(vaultKey))
        assertFalse(CoverCacheKeys.isVaultKey(key))
    }

    // ---- 任务3 PDF 大纲扁平化纯逻辑 ----
    @Test fun pdfOutlineFlattenDepthFirst() {
        val tree = listOf(
            OutlineNode("第一章", 0, listOf(
                OutlineNode("1.1 背景", 2),
                OutlineNode("1.2 方法", 5, listOf(OutlineNode("1.2.1 细节", 7)))
            )),
            OutlineNode("第二章", 10)
        )
        val flat = PdfOutline.flatten(tree, 20)
        assertEquals(listOf("第一章", "1.1 背景", "1.2 方法", "1.2.1 细节", "第二章"), flat.map { it.title })
        assertEquals(listOf(0, 1, 1, 2, 0), flat.map { it.depth })
        assertEquals(listOf(0, 2, 5, 7, 10), flat.map { it.pageIndex })
    }

    @Test fun pdfOutlineClampAndFallback() {
        val tree = listOf(
            OutlineNode(null, -1),
            OutlineNode("  ", 9999),
            OutlineNode("  标题  ", 3)
        )
        val flat = PdfOutline.flatten(tree, 20)
        assertEquals("未命名", flat[0].title)
        assertEquals(0, flat[0].pageIndex)
        assertEquals("未命名", flat[1].title)
        assertEquals(19, flat[1].pageIndex)
        assertEquals("标题", flat[2].title)
        // 总页数未知时页码钳到 0
        assertEquals(0, PdfOutline.clampPage(5, 0))
        assertEquals(0, PdfOutline.clampPage(5, -1))
    }

    @Test fun pdfOutlineEmptyStates() {
        assertTrue(PdfOutline.flatten(null, 10).isEmpty())
        assertTrue(PdfOutline.flatten(emptyList(), 10).isEmpty())
    }
}
