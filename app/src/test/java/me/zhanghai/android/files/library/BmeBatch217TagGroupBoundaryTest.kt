package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第217批：标签全角归一与单条批量同口径、分组名单重名大小写边界纯逻辑单测（断言手工复算）。 */
class BmeBatch217TagGroupBoundaryTest {

    @Test fun fullwidthTagNormalize() {
        // 全角空格首尾与内部归一为半角再 trim 转小写：全角空格+SciFi+全角空格 -> scifi
        assertEquals("scifi", TagFilter.normalize("　SciFi　"))
        assertEquals("scifi", BatchTags.normalizeOne("　SciFi　"))
        assertEquals("", TagFilter.normalize("　　"))
        assertEquals("", BatchTags.normalizeOne("　"))
        // 全角逗号顿号在单标签入口按第一段取，与 parseInput 分词口径一致
        assertEquals("aa", BatchTags.normalizeOne("aa，bb"))
        assertEquals("aa", BatchTags.normalizeOne("aa、bb"))
        assertEquals(listOf("aa", "bb"), BatchTags.parseInput("aa　bb"))
        assertEquals(listOf("aa", "bb"), BatchTags.parseInput("aa，bb"))
        // 全角与半角同词在筛选AND下命中同一标签
        assertTrue(TagFilter.matchesAll(listOf("SciFi"), listOf("　scifi　")))
        assertFalse(TagFilter.matchesAll(listOf("SciFi"), listOf("other")))
    }

    @Test fun singleAndBatchTagLimitsUnify() {
        // 单条与批量同走 BatchTags.normalizeAll：最多8个、每项24字符、全角空白兼容
        val nine = (1..9).map { "t" + it }
        assertEquals(8, BatchTags.normalizeAll(nine).size)
        assertEquals(24, BatchTags.normalizeAll(listOf("x".repeat(30))).first().length)
        assertEquals(listOf("a", "b"), BatchTags.normalizeAll(listOf(" A ", "　b　", "a", "")))
        // 大小写去重保序：SciFi 与 scifi 同标签只留首个规范化结果
        assertEquals(listOf("scifi"), BatchTags.normalizeAll(listOf("SciFi", "scifi")))
        // 批量添加达上限截断保序、移除差集规范化比较（全角空格同词可移除）
        assertEquals(listOf("a", "b"), BatchTags.added(listOf("a"), listOf("b", "A")))
        assertEquals(listOf("b"), BatchTags.removed(listOf("a", "b"), listOf("　A　")))
    }

    @Test fun groupNameDuplicateCaseBoundary() {
        // 分组名单重名大小写不敏感、trim后再比：My Group 与 my group 重名，异名不重名，空名不算重名（由空校验单拦）
        assertTrue(GroupNameValidation.isDuplicate("My Group", listOf("my group")))
        assertTrue(GroupNameValidation.isDuplicate("  my group ", listOf("MY GROUP")))
        assertFalse(GroupNameValidation.isDuplicate("Other", listOf("my group")))
        assertFalse(GroupNameValidation.isDuplicate("", listOf("my group")))
        // validate：空名 EMPTY、重名 DUPLICATE、合法 OK 且保留原始 trimmed 名
        assertEquals(GroupNameValidation.Status.EMPTY, GroupNameValidation.validate("　", emptyList()).status)
        assertEquals(GroupNameValidation.Status.DUPLICATE, GroupNameValidation.validate("my group", listOf("My Group")).status)
        val ok = GroupNameValidation.validate("  New Group ", listOf("My Group"))
        assertEquals(GroupNameValidation.Status.OK, ok.status)
        assertEquals("New Group", ok.normalizedName)
    }
}
