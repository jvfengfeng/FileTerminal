package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B425 vault row tags overflow and note gate pure logic. Hand computed.
class BmeBatch425VaultListTagTest {

    @Test fun overflowSummaryHeadAndCount() {
        // 3 tags: plain join ("#a #b #c" length 8)
        assertEquals("#a #b #c", VaultTags.tagOverflowSummary425(listOf("a", "b", "c")))
        // 4 tags: head 3 + suffix
        assertEquals("#a #b #c …共4个", VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d")))
        // 8 tags: head 3 + suffix total 8
        assertEquals("#a #b #c …共8个", VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d", "e", "f", "g", "h")))
        assertEquals("", VaultTags.tagOverflowSummary425(null))
        assertEquals("", VaultTags.tagOverflowSummary425(emptyList()))
        assertEquals("#one", VaultTags.tagOverflowSummary425(listOf(" one ")))
        assertEquals("#a", VaultTags.tagOverflowSummary425(listOf("a", "A")))
    }

    @Test fun secondaryLineTagsWinAndNoteGate() {
        assertEquals("#a #b", VaultRowInfo.secondaryLine425(listOf("a", "b"), "备注x"))
        assertEquals("备注x", VaultRowInfo.secondaryLine425(emptyList(), " 备注x "))
        assertEquals("", VaultRowInfo.secondaryLine425(emptyList(), "  "))
        // 5 tags overflow wins over note
        assertEquals("#a #b #c …共5个", VaultRowInfo.secondaryLine425(listOf("a", "b", "c", "d", "e"), "note"))
    }

    @Test fun regressionTagsTextAndNorm() {
        assertEquals("#one #two", VaultRowInfo.tagsText(listOf("one", "two")))
        assertEquals("", VaultRowInfo.tagsText(emptyList()))
        assertEquals(listOf("a", "b"), VaultTags.normalizeAll(listOf(" A ", "b", "a")))
        assertEquals("#one #two", VaultTags.commonTagsText341(listOf("one", "two")))
        assertFalse(VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d", "e")).contains("#e"))
        assertTrue(VaultTags.tagOverflowSummary425(listOf("a", "b", "c", "d", "e")).contains("共5个"))
    }
}
