package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第333批 保险箱浏览多选与导入进度 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch333VaultBarProgressTest {

    @Test fun selectionBarScrollGate() {
        // 超可用宽才横滑；等宽与不足不滑；可用宽 0 不滑；负内容不滑
        assertTrue(VaultRowInfo.shouldScrollSelectionBar333(900, 360))
        assertFalse(VaultRowInfo.shouldScrollSelectionBar333(360, 360))
        assertFalse(VaultRowInfo.shouldScrollSelectionBar333(300, 360))
        assertFalse(VaultRowInfo.shouldScrollSelectionBar333(900, 0))
        assertFalse(VaultRowInfo.shouldScrollSelectionBar333(-5, 360))
    }

    @Test fun unlockErrorTextGate() {
        // 只去首尾空白判空转发，不断言截断（截断交给渲染省略）
        assertEquals("", VaultRowInfo.unlockErrorText333(null))
        assertEquals("", VaultRowInfo.unlockErrorText333("  "))
        assertEquals("暗码错误", VaultRowInfo.unlockErrorText333(" 暗码错误 "))
    }

    @Test fun ingestCurrentLineVariants() {
        // 名与项序同源：有名单拼项序；名空只显项序；负索引钳第 1 项；负总钳 0
        assertEquals("a.txt（3/10）", VaultRowInfo.ingestCurrentLine333("a.txt", 2, 10))
        assertEquals("1/10", VaultRowInfo.ingestCurrentLine333("", 0, 10))
        assertEquals("1/10", VaultRowInfo.ingestCurrentLine333("   ", -3, 10))
        assertEquals("x（1/0）", VaultRowInfo.ingestCurrentLine333(" x ", 0, -1))
    }

    @Test fun baseLineRegression() {
        // 第81/197/234批回归：文件夹与文件副行口径不变
        assertEquals("文件夹 · 0 项", VaultRowInfo.baseLine(true, 0, "", ""))
        assertEquals("1 KB · 2024-01-01", VaultRowInfo.baseLine(false, 0, "1 KB", "2024-01-01"))
        assertEquals("1 KB", VaultRowInfo.baseLine(false, 0, "1 KB", ""))
        assertFalse(VaultRowInfo.hasBaseLine(false, "", ""))
    }
}
