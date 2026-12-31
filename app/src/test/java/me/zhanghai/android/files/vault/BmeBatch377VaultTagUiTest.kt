package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch377VaultTagUiTest {
    @Test fun clampInputs() {
        assertEquals("", VaultTagUi377.clampTagInput377(null))
        assertEquals("", VaultTagUi377.clampTagInput377(""))
        assertEquals("科幻 小说", VaultTagUi377.clampTagInput377("科幻 小说"))
        assertEquals(199, VaultTagUi377.clampTagInput377("a".repeat(250)).length)
        assertTrue(VaultTagUi377.clampTagInput377("a".repeat(250)).all { it == 'a' })
        assertEquals(10, VaultTagUi377.clampRemoveInput377("a".repeat(10)).length)
        assertEquals(199, VaultTagUi377.clampRemoveInput377("b".repeat(300)).length)
    }
    @Test fun canSaveBatchGate() {
        assertFalse(VaultTagUi377.canSaveBatch377(0, 0, false))
        assertFalse(VaultTagUi377.canSaveBatch377(-1, -2, false))
        assertTrue(VaultTagUi377.canSaveBatch377(1, 0, false))
        assertTrue(VaultTagUi377.canSaveBatch377(0, 2, false))
        assertTrue(VaultTagUi377.canSaveBatch377(0, 0, true))
    }
    @Test fun replacementAndRegression() {
        assertEquals("编辑标签/备注", VaultTagUi377.singleEditTitle377())
        assertEquals(emptyList<String>(), VaultTagUi377.replacementTags377(null))
        assertEquals(emptyList<String>(), VaultTagUi377.replacementTags377(listOf(" ", "")))
        assertEquals(listOf("scifi", "novel", "sci-fi"), VaultTagUi377.replacementTags377(listOf(" SciFi ", "NOVEL", "sci-fi")))
        assertEquals(24, VaultTagUi377.replacementTags377(listOf("x".repeat(30)))[0].length)
        assertEquals("#one #two", VaultTags.commonTagsText341(listOf("one", "two")))
        assertEquals(listOf("a", "b"), VaultTags.applyEdit(listOf("a", "c"), listOf("b"), listOf("c")))
    }
}
