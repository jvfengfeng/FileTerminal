package me.zhanghai.android.files.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch115ProgressSaveTest {

    @Test fun pdfSaveDueThrottle() {
        // 同页去重（跳页回落到已存页也不重写）
        assertFalse(ReaderBounds.pdfPageDueForSave(5, 5, 0L, 10_000L, 20))
        // 距上次保存 699ms 不存、满 700ms 存
        assertFalse(ReaderBounds.pdfPageDueForSave(5, 6, 1000L, 1699L, 20))
        assertTrue(ReaderBounds.pdfPageDueForSave(5, 6, 1000L, 1700L, 20))
        // 末页（索引 total-1=19）必存，即使节流窗口未满
        assertTrue(ReaderBounds.pdfPageDueForSave(5, 19, 1000L, 1100L, 20))
        // 首次保存（lastSaveAtMs=0）必存
        assertTrue(ReaderBounds.pdfPageDueForSave(0, 1, 0L, 5000L, 20))
        // 单页文档：0 页与已存同页，去重优先于末页必存
        assertFalse(ReaderBounds.pdfPageDueForSave(0, 0, 0L, 5000L, 1))
        // total 未知：末页规则不触发，只看节流时间
        assertFalse(ReaderBounds.pdfPageDueForSave(5, 9, 1000L, 1200L, 0))
        assertTrue(ReaderBounds.pdfPageDueForSave(5, 9, 1000L, 2000L, 0))
        // 负时间差（时钟回拨）不存
        assertFalse(ReaderBounds.pdfPageDueForSave(5, 6, 2000L, 1000L, 20))
    }
}
