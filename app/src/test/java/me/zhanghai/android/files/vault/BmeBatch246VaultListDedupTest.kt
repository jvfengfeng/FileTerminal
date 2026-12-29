package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch246VaultListDedupTest {

    @Test fun statsLineWithoutCounts() {
        // 只报占用量不报计数：双段/单段/皆空三档；计数段交命中行与标题
        assertEquals("明文 1.0 KB · 密文 2.0 KB", VaultRowInfo.statsLineWithoutCounts("1.0 KB", "2.0 KB"))
        assertEquals("明文 1.0 KB", VaultRowInfo.statsLineWithoutCounts("1.0 KB", ""))
        assertEquals("密文 2.0 KB", VaultRowInfo.statsLineWithoutCounts("  ", "2.0 KB"))
        assertEquals("", VaultRowInfo.statsLineWithoutCounts(null, null))
        // 既有副行口径复核不变
        assertEquals("文件夹 · 3 项", VaultRowInfo.baseLine(true, 3, "", ""))
        assertEquals("1.0 KB · 2026-01-01", VaultRowInfo.baseLine(false, 0, "1.0 KB", "2026-01-01"))
    }

    @Test fun pinnedSuffixMarker() {
        // 置顶加文字标记与图标并行；未置顶空串逐字不变；与副行拼接在调用方
        assertEquals(" · 已置顶", VaultRowInfo.pinnedSuffix(true))
        assertEquals("", VaultRowInfo.pinnedSuffix(false))
        assertTrue(VaultPin.isPinned(1L))
        assertEquals(0L, VaultPin.clampedPinnedAt(-5L))
    }

    @Test fun displayHitNameTruncation() {
        // 手工复算：cap=28，名长 40 无扩展 -> 省略号 + 前 27 字，总长 28；含 .jpg(4 字)：headBudget=28-1-4=23，总长 28
        val longNoExt = "a".repeat(40)
        val cutNoExt = VaultSearch.displayHitName(longNoExt)
        assertEquals(28, cutNoExt.length)
        assertTrue(cutNoExt.startsWith("\u2026"))
        assertEquals("\u2026" + "a".repeat(27), cutNoExt)
        val longJpg = "b".repeat(36) + ".jpg"
        val cutJpg = VaultSearch.displayHitName(longJpg)
        assertEquals("\u2026" + "b".repeat(23) + ".jpg", cutJpg)
        assertEquals(28, cutJpg.length)
        // 短名原样与空格修剪；恰 28 字不截
        assertEquals("ok.txt", VaultSearch.displayHitName("  ok.txt  "))
        assertEquals("c".repeat(28), VaultSearch.displayHitName("c".repeat(28)))
        assertEquals("", VaultSearch.displayHitName(null))
        // 既有命中计数与截断口径复核不变（第234批）
        assertEquals("找到 5 项", VaultSearch.matchCountLine(5, 5))
        assertEquals("找到多于 200 项，仅显示前 200 项；请缩小关键词范围", VaultSearch.matchCountLine(250, 200))
    }
}
