package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.TtsSettings
import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.vault.VaultSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch3Test {

    private fun node(id: String, parentId: String?, name: String, dir: Boolean = false) =
        VaultNode(id, parentId, name, dir, 1L, 0L, null)

    // ---- 任务1 保险箱内按文件名搜索纯逻辑 ----
    @Test fun vaultSearchMatchesCaseInsensitiveContains() {
        assertTrue(VaultSearch.matches("Report.PDF", "report"))
        assertTrue(VaultSearch.matches("报告 2024.docx", "报告"))
        assertFalse(VaultSearch.matches("song.mp3", "pdf"))
        assertFalse(VaultSearch.matches("anything", ""))
        assertFalse(VaultSearch.matches("anything", "   "))
    }

    @Test fun vaultSearchRecursiveWithDirFirstAndPathLabel() {
        val nodes = listOf(
            node("d1", null, "工作", dir = true),
            node("d2", "d1", "相机", dir = true),
            node("f1", "d2", "IMG_0001.jpg"),
            node("f2", "d1", "img-backup.zip"),
            node("f3", null, "photo.png"),
            node("f4", "d2", "notes.txt")
        )
        val hits = VaultSearch.search(nodes, "img")
        assertEquals(2, hits.size)
        assertEquals(listOf("f2", "f1"), hits.map { it.node.id }) // 同为无后缀序号由名字升序：img-backup 在 IMG_ 前
        assertEquals("工作", hits[0].pathLabel)
        assertEquals("工作 / 相机", hits[1].pathLabel)
        // 根目录命中
        val rootHits = VaultSearch.search(nodes, "photo")
        assertEquals("", rootHits.single().pathLabel)
    }

    @Test fun vaultSearchEmptyKeywordAndCap() {
        val nodes = (0 until 250).map { node("n$it", null, "file$it.txt") }
        assertTrue(VaultSearch.search(nodes, "  ").isEmpty())
        assertTrue(VaultSearch.search(nodes, "").isEmpty())
        assertEquals(VaultSearch.MAX_RESULTS, VaultSearch.search(nodes, "file").size)
    }

    @Test fun vaultSearchFolderHitKeepsOwnPath() {
        val nodes = listOf(
            node("d1", null, "照片", dir = true),
            node("f1", "d1", "照片1.jpg")
        )
        val hits = VaultSearch.search(nodes, "照片")
        assertEquals(2, hits.size)
        assertEquals("d1", hits.first().node.id) // 文件夹排在文件前
        assertEquals("", hits.first().pathLabel) // 文件夹自己的所在路径在其父级，根为 ""
        assertEquals("照片", hits[1].pathLabel)
    }

    // ---- 任务2 小说 TTS 语速/音调持久化纯逻辑 ----
    @Test fun ttsSettingsRestoreClampsToGear() {
        assertEquals(1.0f, TtsSettings.restoreSpeechRate(1.0f))
        assertEquals(1.5f, TtsSettings.restoreSpeechRate(1.5f))
        assertEquals(0.5f, TtsSettings.restoreSpeechRate(0.1f))
        assertEquals(2.0f, TtsSettings.restoreSpeechRate(99f))
        assertEquals(1.0f, TtsSettings.restoreSpeechRate(Float.NaN))
        assertEquals(1.0f, TtsSettings.restoreSpeechRate(Float.POSITIVE_INFINITY))
        assertEquals(1.25f, TtsSettings.restoreSpeechRate(1.3f)) // 最近档位
        assertTrue(TtsSettings.isValidSpeechRate(1.5f))
        assertFalse(TtsSettings.isValidSpeechRate(1.4f))
        assertEquals(7, TtsSettings.SPEECH_RATES.size)
    }

    @Test fun ttsSettingsPitchClampAndRange() {
        assertEquals(1.0f, TtsSettings.restorePitch(1.0f))
        assertEquals(0.5f, TtsSettings.restorePitch(0.0f))
        assertEquals(1.5f, TtsSettings.restorePitch(42f))
        assertEquals(1.25f, TtsSettings.restorePitch(1.2f))
        assertTrue(TtsSettings.isValidPitch(0.75f))
        assertFalse(TtsSettings.isValidPitch(9f))
        assertEquals(1.0f, TtsSettings.pitch(Float.NaN))
        assertEquals(2.0f, TtsSettings.speechRate(9f))
    }

    // ---- 任务3 进度单条清除纯逻辑 ----
    @Test fun progressRemovalOnlyRemovesTargetKey() {
        val p1 = MediaProgress("f:/a", MediaLibrary.TYPE_NOVEL, "A", 3, null, 100, 10)
        val p2 = MediaProgress("v:n1", MediaLibrary.TYPE_VIDEO, "B", 50, null, 200, 100)
        val table = mapOf("f:/a" to p1, "v:n1" to p2)
        val next = ProgressRemovalLogic.removed(table, "f:/a")
        assertEquals(1, next.size)
        assertNull(next["f:/a"])
        assertEquals(p2, next["v:n1"]) // 另一条不受影响
        assertEquals(2, table.size) // 输入表未被修改
    }

    @Test fun progressRemovalMissingKeyIsNoOp() {
        val table = mapOf("f:/a" to MediaProgress("f:/a", MediaLibrary.TYPE_NOVEL, "A", 3, null, 100, 10))
        assertEquals(table, ProgressRemovalLogic.removed(table, "f:/missing"))
        assertFalse(ProgressRemovalLogic.contains(table, "f:/missing"))
        assertTrue(ProgressRemovalLogic.contains(table, "f:/a"))
    }
}
