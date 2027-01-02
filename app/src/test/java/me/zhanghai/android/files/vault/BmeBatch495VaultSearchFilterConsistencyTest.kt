package me.zhanghai.android.files.vault

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 第495批：保险箱内搜索与筛选联动一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 VaultManager init/createVault/ingest/createDirectory/rename/delete/
 *  purgeTrashItem/togglePin/listAllNodes/findNode/existsInIndex 与纯逻辑 VaultSearch
 *  search/countMatches/matches/activeSearchNodes、VaultTags.matchesKeyword。
 *  本批真 bug（以单测锁死）：
 *  1) VaultSearch 不排除回收站：误传全量节点即命中回收站顶层与子树，点开后 findNode 判空成幽灵。
 *     修法：search/countMatches 先按父链剔回收站子树（activeSearchNodes），与 listAllNodes 活动口径一致。
 *  2) 标签匹配不归一全角：文件名走 normalizeQuery（全角转半角），VaultTags.matchesKeyword 仅 trim 小写。
 *     修法：标签侧同走 normalizeQuery 再小写比对。
 *  3) 搜索排序与浏览置顶排序双标：旧序纯文件夹优先加名称升序，置顶条目在搜索结果沉底。
 *     修法：改用 VaultPin.compareNodes（置顶组在前、置顶时间倒序、文件夹优先、名称升序），id 终局稳定。
 *  其余面锁死为既有口径：锁定态界面不渲染搜索且暗码搜索词清零、改名只跟新名、彻底删除节点消失
 *  且搜索无残留、保险箱内无用户可选类型筛选与可变排序（浏览为 VaultPin 固定序、搜索现与之同口径）、
 *  空查询与特殊字符字面包含、命中行以 node.id 打开且路径标签正确、同名多条以各自 id 与路径区分。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch495VaultSearchFilterConsistencyTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun vaultDir495(): File = File(context.filesDir, "vault")

    private fun resetVault495() {
        runCatching { VaultManager.lock() }
        vaultDir495().deleteRecursively()
    }

    private fun createVaultWithFiles495(passcode: String, names: List<String>): List<VaultNode> {
        resetVault495()
        VaultManager.init(context)
        assertTrue("建箱应成功", VaultManager.createVault(passcode))
        assertTrue("建箱后应解锁", VaultManager.unlocked.value)
        val srcDir = File(context.cacheDir, "batch495src").apply { mkdirs() }
        val files495 = names.map { n495 ->
            val f495 = File(srcDir, n495)
            f495.writeBytes(("DATA495:" + n495).toByteArray(Charsets.UTF_8))
            f495
        }
        try {
            val res495 = VaultManager.ingest(files495)
            assertTrue("导入应成功: " + res495.failed, res495.failed.isEmpty() && res495.imported == files495.size)
        } finally {
            files495.forEach { it.delete() }
        }
        return VaultManager.listAllNodes()
    }
    @Test fun trashNodesNeverInSearchResults() {
        val pass495 = "495-pass-abc"
        val nodes495 = createVaultWithFiles495(pass495, listOf("keep495.txt", "gone495.txt"))
        assertEquals(2, nodes495.size)
        val goneId495 = nodes495.first { it.name == "gone495.txt" }.id
        assertTrue(VaultManager.delete(goneId495))
        val active495 = VaultManager.listAllNodes()
        assertEquals(1, active495.size)
        val hits495 = VaultSearch.search(active495, "495")
        assertEquals(1, hits495.size)
        assertEquals("keep495.txt", hits495[0].node.name)
        assertEquals(1, VaultSearch.countMatches(active495, "495"))
        val trashTop495 = VaultNode("t495", VaultTrash.TRASH_ROOT_ID, "trashtop495.txt", false, 1L, 0L, null, 100L)
        val trashChild495 = VaultNode("tc495", "t495", "trashchild495.txt", false, 1L, 0L, null)
        val trashedFlag495 = VaultNode("tf495", null, "trashedflag495.txt", false, 1L, 0L, null, 100L)
        val alive495 = VaultNode("a495", null, "alive495.txt", false, 1L, 0L, null)
        val mixed495 = listOf(trashTop495, trashChild495, trashedFlag495, alive495)
        assertEquals(1, VaultSearch.activeSearchNodes(mixed495).size)
        assertEquals(listOf("a495"), VaultSearch.search(mixed495, "495").map { it.node.id })
        assertEquals(1, VaultSearch.countMatches(mixed495, "495"))
    }

    @Test fun tagMatchNormalizesFullWidthKeyword() {
        val fwABC495 = "\uff21\uff22\uff23"
        val fwReport495 = "\uff52\uff45\uff50\uff4f\uff52\uff54"
        val tagged495 = VaultNode("tg495", null, "plain495.bin", false, 1L, 0L, null, 0L, null, 0L, listOf("abc495", "notes"))
        assertTrue(VaultTags.matchesKeyword(tagged495.tags, fwABC495))
        assertFalse(VaultTags.matchesKeyword(tagged495.tags, ""))
        assertFalse(VaultTags.matchesKeyword(tagged495.tags, null))
        assertEquals(listOf("tg495"), VaultSearch.search(listOf(tagged495), fwABC495 + "495").map { it.node.id })
        assertEquals(1, VaultSearch.countMatches(listOf(tagged495), fwABC495 + "495"))
        assertTrue(VaultSearch.matches("Report495.PDF", fwReport495))
    }

    @Test fun searchSortMatchesBrowsePinOrder() {
        val unpinnedFile495 = VaultNode("u1", null, "aaa495.txt", false, 1L, 0L, null)
        val pinnedOld495 = VaultNode("p1", null, "zzz495.txt", false, 1L, 0L, null, 0L, null, 200L)
        val pinnedNew495 = VaultNode("p2", null, "yyy495.txt", false, 1L, 0L, null, 0L, null, 300L)
        val unpinnedDir495 = VaultNode("d1", null, "mmm495", true, 0L, 0L, null)
        val pinnedDir495 = VaultNode("d2", null, "nnn495", true, 0L, 0L, null, 0L, null, 100L)
        val hits495 = VaultSearch.search(listOf(unpinnedFile495, pinnedOld495, pinnedNew495, unpinnedDir495, pinnedDir495), "495")
        assertEquals(listOf("p2", "p1", "d2", "d1", "u1"), hits495.map { it.node.id })
    }

    @Test fun renameAndPurgeAndSameNameRoundTrip() {
        val pass495 = "495-pass-ren"
        val nodes495 = createVaultWithFiles495(pass495, listOf("oldname495.txt", "other495.txt"))
        val target495 = nodes495.first { it.name == "oldname495.txt" }
        val renamed495 = VaultManager.rename(target495.id, "newname495.txt")
        assertEquals(VaultRenameStatus.RENAMED, renamed495.status)
        assertEquals("newname495.txt", renamed495.finalName)
        assertTrue(VaultSearch.search(VaultManager.listAllNodes(), "oldname").isEmpty())
        assertEquals(listOf(target495.id), VaultSearch.search(VaultManager.listAllNodes(), "newname495").map { it.node.id })
        assertTrue(VaultManager.delete(target495.id))
        assertTrue(VaultSearch.search(VaultManager.listAllNodes(), "newname495").isEmpty())
        assertTrue(VaultManager.existsInIndex(target495.id))
        assertTrue(VaultManager.purgeTrashItem(target495.id))
        assertFalse(VaultManager.existsInIndex(target495.id))
        assertTrue(VaultSearch.search(VaultManager.listAllNodes(), "495").none { it.node.id == target495.id })
        val srcDir495 = File(context.cacheDir, "batch495src2").apply { mkdirs() }
        val dup495 = File(srcDir495, "dup495.txt")
        dup495.writeBytes("DUP495A".toByteArray(Charsets.UTF_8))
        try {
            val resA495 = VaultManager.ingest(listOf(dup495))
            assertTrue("导入A应成功: " + resA495.failed, resA495.failed.isEmpty())
            dup495.writeBytes("DUP495B".toByteArray(Charsets.UTF_8))
            val resB495 = VaultManager.ingest(listOf(dup495))
            assertTrue("导入B应成功: " + resB495.failed, resB495.failed.isEmpty())
        } finally { dup495.delete() }
        val dupHits495 = VaultSearch.search(VaultManager.listAllNodes(), "dup495")
        assertEquals(2, dupHits495.size)
        assertEquals(2, dupHits495.map { it.node.id }.toSet().size)
        assertTrue(dupHits495.all { it.pathLabel.isEmpty() })
        assertTrue(dupHits495.all { it.node.parentId == null })
    }

    @Test fun emptyAndSpecialCharQueriesAreGuarded() {
        val nodes495 = listOf(
            VaultNode("s1", null, "a.c495.txt", false, 1L, 0L, null),
            VaultNode("s2", null, "abc495.txt", false, 1L, 0L, null),
            VaultNode("s3", null, "star*495.txt", false, 1L, 0L, null)
        )
        assertTrue(VaultSearch.search(nodes495, "").isEmpty())
        assertTrue(VaultSearch.search(nodes495, "   ").isEmpty())
        val fwSpace495 = "\u3000\u3000"
        assertTrue(VaultSearch.search(nodes495, fwSpace495).isEmpty())
        assertEquals(0, VaultSearch.countMatches(nodes495, " "))
        assertEquals(listOf("s1"), VaultSearch.search(nodes495, "a.c").map { it.node.id })
        assertEquals(listOf("s3"), VaultSearch.search(nodes495, "*").map { it.node.id })
        assertEquals(listOf("s3"), VaultSearch.search(nodes495, "star*").map { it.node.id })
    }

    @Test fun lockedStateAndHitOpenKeyContract() {
        val pass495 = "495-pass-lock"
        val nodes495 = createVaultWithFiles495(pass495, listOf("secret495.txt"))
        assertEquals(1, VaultSearch.countMatches(VaultManager.listAllNodes(), "secret495"))
        VaultManager.lock()
        assertFalse(VaultManager.unlocked.value)
        assertTrue(VaultManager.listAllNodes().isEmpty())
        assertEquals("", SearchKeywordGuard.clearedOnLock("vault", false, "secret495"))
        assertEquals("secret495", SearchKeywordGuard.clearedOnLock("vault", true, "secret495"))
        assertTrue(VaultManager.unlock(pass495))
        assertTrue(VaultManager.createDirectory(null, "folder495"))
        val folderNode495 = VaultManager.listAllNodes().first { it.name == "folder495" }
        val childLabel495 = VaultSearch.search(listOf(folderNode495, VaultNode("kid495", folderNode495.id, "kid495.txt", false, 1L, 0L, null)), "kid495")
        assertEquals(1, childLabel495.size)
        assertEquals("folder495", childLabel495[0].pathLabel)
        val secretId495 = nodes495[0].id
        assertEquals(secretId495, VaultManager.findNode(secretId495)?.id)
        val hit495 = VaultSearch.search(VaultManager.listAllNodes(), "secret495")
        assertEquals(1, hit495.size)
        assertEquals(secretId495, hit495[0].node.id)
        assertEquals("", hit495[0].pathLabel)
        assertTrue(VaultManager.togglePin(secretId495))
        assertEquals(secretId495, VaultManager.findNode(secretId495)?.id)
    }
}
