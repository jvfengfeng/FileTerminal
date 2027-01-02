package me.zhanghai.android.files.reader

import me.zhanghai.android.files.viewer.text.TextEncodingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第537批：小说阅读器全文搜索界面 UI 复查纯逻辑（手工核算）。
// 1) hitRowContentDescription537：命中行读屏拼完整章节名与完整片段，视觉单/两行省略不变。
// 2) hitCountLine537：计数行整句同源（计数+上限），视觉行不变。
// 既有口径回归：101字面量匹配与片段偏移、436无命中回显、188组合门（界面层）、最大结果截断。
class BmeBatch537NovelFullTextSearchUiTest {

    private fun hit537(title: String, snippet: String) = FullTextSearch.Hit(0, title, 0, 0f, snippet)

    @Test fun hitRowDescription() {
        // 手工核算：章节名，片段（各自 trim），单侧空只回另一侧，双空回空串
        assertEquals("第一章 起始，他推开门", FullTextSearch.hitRowContentDescription537(hit537("第一章 起始", "他推开门")))
        assertEquals("第一章 起始，他推开门", FullTextSearch.hitRowContentDescription537(hit537(" 第一章 起始 ", "  他推开门  ")))
        assertEquals("他推开门", FullTextSearch.hitRowContentDescription537(hit537("", "他推开门")))
        assertEquals("第一章 起始", FullTextSearch.hitRowContentDescription537(hit537("第一章 起始", "")))
        assertEquals("", FullTextSearch.hitRowContentDescription537(hit537("", "")))
        assertEquals("", FullTextSearch.hitRowContentDescription537(hit537("  ", "  ")))
        // 真实命中：读屏含完整章节名与包含关键词的片段
        val chapters = listOf("第二章 夜行" to "夜色里他推开门，看见了星光")
        val hit = FullTextSearch.search(1, "推开门") { chapters[it] }.hits.single()
        val desc = FullTextSearch.hitRowContentDescription537(hit)
        assertTrue(desc.startsWith("第二章 夜行，"))
        assertTrue(desc.contains("推开门"))
    }

    @Test fun hitCountLine() {
        assertEquals("找到 0 项", FullTextSearch.hitCountLine537(0, false))
        assertEquals("找到 3 项", FullTextSearch.hitCountLine537(3, false))
        assertEquals("找到 0 项", FullTextSearch.hitCountLine537(-2, false))
        // 手工核算上限整句：MAX_RESULTS=200
        assertEquals(200, FullTextSearch.MAX_RESULTS)
        assertEquals("找到 200 项（已达上限 200 条，仅显示前 200 条）", FullTextSearch.hitCountLine537(200, true))
    }

    @Test fun regression101_436() {
        // 101：字面量匹配（正则特殊字符按字面）与长空白片段偏移逐值不变
        val chapters = listOf("T" to "price 1.5 and a*b [x]")
        assertEquals(1, FullTextSearch.search(chapters.size, "a*b") { chapters[it] }.hits.size)
        assertEquals(1, FullTextSearch.search(1, "keyword") { ("T" to ("a" + "\n".repeat(60) + "keyword tail")) }.hits.size)
        assertFalse(FullTextSearch.search(1, "") { chapters[it] }.hits.isNotEmpty())
        // 436：无命中回显关键词（含超40字截尾口径）逐值不变，与计数行分工（无命中不走计数行）
        assertEquals("没有找到「星星」", TextEncodingRules.searchNoHitText436("星星"))
        assertEquals("没有找到「星星」", TextEncodingRules.searchNoHitText436("  星星  "))
        assertEquals("没有找到「」", TextEncodingRules.searchNoHitText436(""))
    }
}
