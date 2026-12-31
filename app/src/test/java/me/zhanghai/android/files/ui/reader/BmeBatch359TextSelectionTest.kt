package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

// 第359批：文本选择与浮动工具栏复查纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch359TextSelectionTest {

    @Test fun paragraphIndexWeightedEndsAndMiddle() {
        // 三段各10字：0 -> 第一段；0.5 -> 第二段（累计15界）；1 -> 最后一段
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 0f, 100))
        assertEquals(1, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 0.5f, 100))
        assertEquals(2, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 1f, 100))
    }

    @Test fun paragraphIndexWeightedBoundary() {
        // 三段各10字：0.33 -> ceil(9.9)=10 落在第一段界内 -> 0；0.34 -> ceil(10.2)=11 -> 1
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 0.33f, 100))
        assertEquals(1, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 0.34f, 100))
    }

    @Test fun paragraphIndexWeightedUneven() {
        // 长短悬殊（100字长段 + 10 + 10）：进度 0.5 等分原会给第2段，加权后仍在长段 -> 0；0.9 -> target=ceil(108)=108 -> 第二段 1
        val longPara = "a".repeat(100) + "\n\n" + "b".repeat(10) + "\n\n" + "c".repeat(10)
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction(longPara, 0.5f, 100))
        assertEquals(1, ParagraphCopy.paragraphIndexAtFraction(longPara, 0.9f, 100))
    }

    @Test fun paragraphIndexWeightedClampAndFallback() {
        // 越界钳端、空章回 -1、maxValue 非正回 0、单段恒 0
        assertEquals(2, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", 2f, 100))
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb\n\ncccccccccc", -1f, 100))
        assertEquals(-1, ParagraphCopy.paragraphIndexAtFraction("", 0.5f, 100))
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("aaaaaaaaaa\n\nbbbbbbbbbb", 0.5f, 0))
        assertEquals(0, ParagraphCopy.paragraphIndexAtFraction("onlyonepara", 0.99f, 100))
    }
}

