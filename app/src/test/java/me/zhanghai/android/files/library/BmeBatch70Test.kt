package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultBatchRename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch70Test {

    private fun entry(key: String, title: String, value: Long, total: Long, readOverride: Boolean? = null): MediaEntry {
        val item = MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = 1L, readOverride = readOverride)
        val progress = if (total <= 0L && value == 0L) null else MediaProgress(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, value = value, extra = null, updatedAt = 1L, total = total)
        return MediaEntry(item, progress)
    }

    private fun renamedItem(id: String, name: String, entry: MediaEntry?) = VaultBatchRename.Item(id, null, name, false)

    @Test fun seqPadZeroAndExtension() {
        // 手工核算：旧名 photo.jpg，规则 seq 起始 7、位数 2；第 0 项序号=07 -> photo07.jpg
        // 扩展名保留：后缀 _new 拼在扩展名前 -> pic_new08.png（起始 7 + 下标 1 = 8，补零 08）
        val rule1 = VaultBatchRename.Rule(seqEnabled = true, seqStart = 7, seqWidth = 2)
        assertEquals("photo07.jpg", VaultBatchRename.applyTo("photo.jpg", false, rule1, 0))
        val rule2 = VaultBatchRename.Rule(suffix = "_new", seqEnabled = true, seqStart = 7, seqWidth = 2)
        assertEquals("pic_new08.png", VaultBatchRename.applyTo("pic.png", false, rule2, 1))
        // 目录不拆扩展名：my.folder 加前缀 pre- -> pre-my.folder（整体当基名）
        val rule3 = VaultBatchRename.Rule(prefix = "pre-")
        assertEquals("pre-my.folder", VaultBatchRename.applyTo("my.folder", true, rule3, 0))
        // 无扩展名文件：README + 序号 3（起始 3 位数 1 下标 0）-> README3
        val rule4 = VaultBatchRename.Rule(seqEnabled = true, seqStart = 3, seqWidth = 1)
        assertEquals("README3", VaultBatchRename.applyTo("README", false, rule4, 0))
    }

    @Test fun findReplaceAndNoHit() {
        // 手工核算：old-name.txt 查 old 换 new -> new-name.txt；查不存在的 zzz -> 原名不变
        val rule = VaultBatchRename.Rule(find = "old", replace = "new")
        assertEquals("new-name.txt", VaultBatchRename.applyTo("old-name.txt", false, rule, 0))
        val noHit = VaultBatchRename.Rule(find = "zzz", replace = "new")
        assertEquals("old-name.txt", VaultBatchRename.applyTo("old-name.txt", false, noHit, 0))
        // 组合：前缀 + 查找替换（只作用于基名，不动扩展名）+ 后缀
        val combo = VaultBatchRename.Rule(prefix = "P_", suffix = "_S", find = "old", replace = "new")
        assertEquals("P_new-name_S.txt", VaultBatchRename.applyTo("old-name.txt", false, combo, 0))
        // 查找串出现在扩展名中不应被替换：a.old 查 old 换 new -> a.old（基名 a 无命中）
        assertEquals("a.old", VaultBatchRename.applyTo("a.old", false, rule, 0))
    }

    @Test fun batchDuplicateConflict() {
        // 手工核算：两项旧名同为 same.txt（不同 id）、规则 suffix=X -> 新名同为 sameX.txt。
        // 批内重名只统计会改名的条目：两项新名 != 旧名且同父同名（小写） -> 均为 BATCH_DUPLICATE。
        val items = listOf(
            renamedItem("id1", "same.txt", null),
            renamedItem("id2", "same.txt", null)
        )
        val existing = mapOf<String?, Set<String>>(null to setOf("same.txt"))
        val rule = VaultBatchRename.Rule(suffix = "X")
        val preview = VaultBatchRename.preview(items, existing, rule)
        assertEquals("sameX.txt", preview.items[0].newName)
        assertEquals("sameX.txt", preview.items[1].newName)
        assertTrue(preview.items.all { it.conflict == VaultBatchRename.Conflict.BATCH_DUPLICATE })
        assertTrue(preview.hasBlock)
    }

    @Test fun existingNameConflictAndTrashAndInvalid() {
        // 与同目录现有名冲突：existing 含 keep.txt，a.txt 加前缀 keep 改为 keep.txt -> EXISTING_NAME
        val items = listOf(renamedItem("id1", "a.txt", null))
        val existing = mapOf<String?, Set<String>>(null to setOf("a.txt", "keep.txt"))
        val rule = VaultBatchRename.Rule(find = "a", replace = "keep")
        val p1 = VaultBatchRename.preview(items, existing, rule)
        assertEquals("keep.txt", p1.items[0].newName)
        assertEquals(VaultBatchRename.Conflict.EXISTING_NAME, p1.items[0].conflict)

        // 自身旧名不算冲突：规则无变化时新名等于旧名 -> NONE（existing 含自身不误判）
        val p2 = VaultBatchRename.preview(items, existing, VaultBatchRename.Rule())
        assertEquals(VaultBatchRename.Conflict.NONE, p2.items[0].conflict)
        assertEquals(0, p2.changedCount)

        // 回收站条目：标记 TRASH 且整批 blocked
        val trashItems = listOf(VaultBatchRename.Item("t1", null, "gone.txt", false, inTrash = true))
        val p3 = VaultBatchRename.preview(trashItems, existing, VaultBatchRename.Rule(prefix = "n_"))
        assertEquals(VaultBatchRename.Conflict.TRASH, p3.items[0].conflict)
        assertTrue(p3.hasBlock)

        // 名称无效：按实现 isValidName 拒绝含 / 的名称。用例：prefix 含 / -> 新名含斜杠 -> INVALID。
        val bad = VaultBatchRename.Rule(prefix = "x/y_")
        val p4 = VaultBatchRename.preview(items, existing, bad)
        assertEquals(VaultBatchRename.Conflict.INVALID, p4.items[0].conflict)
    }

    @Test fun randomCandidatesScopeAndBoundary() {
        // 手工核算进度边界（percent = value*100/total，向下取整后钳 0..100）：
        // 99/100 -> 99 (<100) 未读完；100/100 -> 100 已读完；0/100 -> 0 未读完；无进度 -> UNREAD 未读完
        val nearDone = entry("f:/near.txt", "临近读完", 99L, 100L)
        assertEquals(99, nearDone.percent)
        assertTrue(RandomOnePicker.candidates(listOf(nearDone), MediaLibrary.SCOPE_LOCAL).size == 1)
        val done = entry("f:/done.txt", "已读完", 100L, 100L)
        assertEquals(100, done.percent)
        assertTrue(RandomOnePicker.candidates(listOf(done), MediaLibrary.SCOPE_LOCAL).isEmpty())
        val unread = entry("f:/unread.txt", "未读", 0L, 100L)
        assertEquals(1, RandomOnePicker.candidates(listOf(unread), MediaLibrary.SCOPE_LOCAL).size)

        // 手动标记优先：percent 100 但 readOverride=false -> UNREAD，未读完仍入选
        val manualUnread = entry("f:/m.txt", "手动未读", 100L, 100L, readOverride = false)
        assertEquals(1, RandomOnePicker.candidates(listOf(manualUnread), MediaLibrary.SCOPE_LOCAL).size)
        // 手动已读：percent 0 但 readOverride=true -> FINISHED，不入选
        val manualDone = entry("f:/m2.txt", "手动已读", 0L, 100L, readOverride = true)
        assertTrue(RandomOnePicker.candidates(listOf(manualDone), MediaLibrary.SCOPE_LOCAL).isEmpty())

        // 作用域隔离：本地只数 f:，保险箱只数 v:
        val vaultUnfinished = entry("v:n1", "箱内未读", 1L, 10L)
        val mixed = listOf(nearDone, vaultUnfinished)
        assertEquals(1, RandomOnePicker.candidates(mixed, MediaLibrary.SCOPE_LOCAL).size)
        assertEquals("f:/near.txt", RandomOnePicker.candidates(mixed, MediaLibrary.SCOPE_LOCAL).single().item.key)
        assertEquals(1, RandomOnePicker.candidates(mixed, MediaLibrary.SCOPE_VAULT).size)
        assertEquals("v:n1", RandomOnePicker.candidates(mixed, MediaLibrary.SCOPE_VAULT).single().item.key)
    }

    @Test fun randomEmptyAndAllFinished() {
        // 空库：候选 0、pick 为 null、文案为「当前媒体库是空的」
        assertEquals(0, RandomOnePicker.candidates(emptyList(), MediaLibrary.SCOPE_LOCAL).size)
        assertNull(RandomOnePicker.pick(emptyList(), MediaLibrary.SCOPE_LOCAL, kotlin.random.Random(1)))
        assertEquals("当前媒体库是空的", RandomOnePicker.emptyMessage(emptyList(), MediaLibrary.SCOPE_LOCAL))

        // 全读完：候选 0、pick 为 null、文案为「都已读完啦，没有未读完的条目」
        val done1 = entry("f:/a.txt", "甲", 10L, 10L)
        val done2 = entry("f:/b.txt", "乙", 5L, 5L)
        val all = listOf(done1, done2)
        assertTrue(RandomOnePicker.candidates(all, MediaLibrary.SCOPE_LOCAL).isEmpty())
        assertNull(RandomOnePicker.pick(all, MediaLibrary.SCOPE_LOCAL, kotlin.random.Random(1)))
        assertEquals("都已读完啦，没有未读完的条目", RandomOnePicker.emptyMessage(all, MediaLibrary.SCOPE_LOCAL))

        // 作用域下无条目但另一作用域有条目：local 作用域视角下空库文案（不越界计数）
        val vaultOnly = listOf(entry("v:n1", "箱", 1L, 10L))
        assertEquals("当前媒体库是空的", RandomOnePicker.emptyMessage(vaultOnly, MediaLibrary.SCOPE_LOCAL))
        // vault 作用域下该条目未读完：候选为 1；emptyMessage 仅在候选为空时调用，
        // 其文案口径：vault 作用域下条目存在(1 项)但未读完时 scoped 非空 -> 落入「都已读完啦」分支。
        // 该分支文案在「存在条目」时并非空库语义，仅作防误用提示；本测试只断言候选与 local 空库文案。
        assertEquals(1, RandomOnePicker.candidates(vaultOnly, MediaLibrary.SCOPE_VAULT).size)
    }

    @Test fun pickReturnsCandidateOnly() {
        val a = entry("f:/a.txt", "甲", 1L, 10L)
        val b = entry("f:/b.txt", "乙", 10L, 10L)
        val picked = RandomOnePicker.pick(listOf(a, b), MediaLibrary.SCOPE_LOCAL, kotlin.random.Random(42))
        assertNotNull(picked)
        assertEquals("f:/a.txt", picked!!.item.key)
        // 保险箱作用域无本地候选 -> null
        assertNull(RandomOnePicker.pick(listOf(a), MediaLibrary.SCOPE_VAULT, kotlin.random.Random(42)))
    }
}
