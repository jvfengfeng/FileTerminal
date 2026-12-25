package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * library.json 向后兼容：旧格式（无 favorite/read/total 字段）可读；
 * 新写入的字段在下次解析时可被完整恢复。用 Robolectric 提供真实私有目录。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaLibraryCompatTest {

    private lateinit var context: Context
    private lateinit var file: File

    @Before fun setUp() {
        // 隔离：清除其他测试类注入的加密桥，避免静态状态串扰（本类按明文 v1 语义验证）
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.cipher = null
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onUnlocked = null
        me.zhanghai.android.files.core.content.VaultMetadataCiphers.onLocked = null
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.let { it.deleteRecursively() }
        file = File(context.filesDir, "library.json")
        file.parentFile.mkdirs()
    }

    private fun writeOldJson() {
        file.writeText(
            """{"groups":[{"id":"g1","type":"novel","name":"组","createdAt":1,"scope":"vault","items":[{"key":"v:n1","addedAt":10}]}],"items":[{"key":"v:n1","type":"novel","title":"旧小说","addedAt":10}],"titles":{"v:n1":"旧小说"},"progress":{"v:n1":{"type":"novel","title":"旧小说","value":5,"extra":null,"updatedAt":100}}}"""
        )
    }

    @Test fun oldJsonLoadsWithDefaults() {
        writeOldJson()
        MediaLibrary.init(context)
        val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
        assertEquals(1, items.size)
        assertEquals("旧小说", items[0].title)
        assertFalse(items[0].favorite)
        assertNull(items[0].readOverride)
        val p = MediaLibrary.getProgress("v:n1")
        assertNotNull(p)
        assertEquals(5L, p!!.value)
        assertEquals(0L, p.total) // 旧记录无 total -> 0
    }

    @Test fun newFieldsRoundTrip() {
        writeOldJson()
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n2", "新漫画"))
        assertTrue(MediaLibrary.setFavorite("v:n2", true))
        assertTrue(MediaLibrary.setReadOverride("v:n2", true))
        MediaLibrary.setProgress("v:n2", MediaLibrary.TYPE_NOVEL, "新漫画", 3, null, 9)
        // setProgress 同步写盘是后台合并的；轮询等落盘（CI 慢机固定 sleep 易 flaky）：等文件出现新字段再重 init
        run {
            val deadline = System.currentTimeMillis() + 5000
            while (System.currentTimeMillis() < deadline) {
                val txt = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                if (txt.contains("\"favorite\"") && txt.contains("\"read\"") && txt.contains("新漫画")) break
                Thread.sleep(100)
            }
        }
        val items = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
        val n2 = items.first { it.key == "v:n2" }
        assertTrue(n2.favorite)
        assertEquals(true, n2.readOverride)
        assertEquals(3L, MediaLibrary.getProgress("v:n2")!!.value)
        assertEquals(9L, MediaLibrary.getProgress("v:n2")!!.total)
        // 重新 init 模拟重启：新字段应从文件恢复
        MediaLibrary.init(context)
        val reloaded = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT)
            .first { it.key == "v:n2" }
        assertTrue(reloaded.favorite)
        assertEquals(true, reloaded.readOverride)
        assertEquals(9L, MediaLibrary.getProgress("v:n2")!!.total)
    }

    @Test fun groupItemsCarryFavoriteFlag() {
        writeOldJson()
        MediaLibrary.init(context)
        assertTrue(MediaLibrary.setFavorite("v:n1", true)) // n1 已登记（items 中）
        val fromGroup = MediaLibrary.groupItems("g1")
        assertEquals(1, fromGroup.size)
        assertTrue(fromGroup[0].favorite)
    }
}
