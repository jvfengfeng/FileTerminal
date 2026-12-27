package me.zhanghai.android.files.vault

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VaultHeaderAndIndexTest {

    private fun headerJson(overrides: Map<String, Any>): String {
        val (header, _) = VaultHeader.create("test-pass-123")
        val obj = JSONObject(header.toJson())
        overrides.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    @Test fun createAndUnwrapRoundTrip() {
        val (header, masterKey) = VaultHeader.create("test-pass-123")
        val parsed = VaultHeader.fromJson(header.toJson())
        val unwrapped = VaultHeader.unwrapMasterKey(parsed, "test-pass-123")
        assertArrayEquals(masterKey, unwrapped)
        assertNull(VaultHeader.unwrapMasterKey(parsed, "wrong-pass"))
    }

    @Test fun rewrapChangesPasscodeKeepsMasterKey() {
        // 低成本 Argon2 参数（iterations=1, memoryKiB=8MiB 下限）避免 CI 变慢；生产走头部原参数
        val (header, masterKey) = VaultHeader.create("test-pass-123")
        val rewrapped = VaultHeader.rewrapMasterKey(header, masterKey, "new-pass-456", iterations = 1, memoryKiB = VaultCrypto.MIN_MEMORY_KIB, parallelism = 1)
        val parsed = VaultHeader.fromJson(rewrapped.toJson())
        assertArrayEquals(masterKey, VaultHeader.unwrapMasterKey(parsed, "new-pass-456"))
        assertNull(VaultHeader.unwrapMasterKey(parsed, "test-pass-123"))
        assertEquals(header.chunkSize, parsed.chunkSize)
        assertEquals(1, parsed.iterations)
        assertEquals(VaultCrypto.MIN_MEMORY_KIB, parsed.memoryKiB)
        assertFalse(parsed.salt.contentEquals(header.salt))
    }

    @Test fun fromJsonRejectsOutOfRangeParams() {
        assertThrows(VaultUnsupportedException::class.java) {
            VaultHeader.fromJson(headerJson(mapOf("iterations" to (VaultCrypto.MAX_ITERATIONS + 1))))
        }
        assertThrows(VaultUnsupportedException::class.java) {
            VaultHeader.fromJson(headerJson(mapOf("memoryKiB" to (VaultCrypto.MAX_MEMORY_KIB + 1))))
        }
        assertThrows(VaultUnsupportedException::class.java) {
            VaultHeader.fromJson(headerJson(mapOf("parallelism" to (VaultCrypto.MAX_PARALLELISM + 1))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            VaultHeader.fromJson(headerJson(mapOf("chunkSize" to 1024)))
        }
        assertThrows(VaultUnsupportedException::class.java) {
            VaultHeader.fromJson(headerJson(mapOf("version" to 99)))
        }
    }

    private fun node(id: String, parentId: String?, name: String, dir: Boolean, size: Long = 0) =
        VaultNode(id, parentId, name, dir, size, 0L, null)

    @Test fun indexJsonRoundTripPreservesTree() {
        val index = VaultIndex().apply {
            add(node("d1", null, "folder", true))
            add(node("f1", "d1", "a.txt", false, 10))
            add(node("f2", null, "b.txt", false, 20))
        }
        val restored = VaultIndex.fromJson(index.toJson())
        assertEquals(listOf("d1", "f2"), restored.children(null).map { it.id })
        assertEquals(listOf("f1"), restored.children("d1").map { it.id })
        assertEquals(2, restored.fileCount())
        assertEquals(1, restored.folderCount())
        assertEquals(30L, restored.totalSize())
        assertEquals(listOf("d1", "f1"), restored.pathOf(restored.get("f1")!!).map { it.id })
    }

    @Test fun uniqueNameAndRenameMoveSemantics() {
        val index = VaultIndex().apply {
            add(node("f1", null, "a.txt", false, 1))
            add(node("f2", null, "a.txt", false, 1))
        }
        // add 不做去重（入库层保证），uniqueName 供写入路径生成不重名
        assertEquals("a (1).txt", index.uniqueName(null, "a.txt"))
        assertEquals("a (2).txt", VaultIndex().apply {
            add(node("1", null, "a.txt", false)); add(node("2", null, "a (1).txt", false))
        }.uniqueName(null, "a.txt"))
        index.rename("f1", "renamed.txt")
        assertEquals("renamed.txt", index.get("f1")!!.name)
        index.move("f1", null, "a.txt")
        assertEquals("a.txt", index.get("f1")!!.name)
    }

    @Test fun removeDeletesSubtreeAndReturnsThem() {
        val index = VaultIndex().apply {
            add(node("d1", null, "folder", true))
            add(node("d2", "d1", "sub", true))
            add(node("f1", "d2", "deep.txt", false, 5))
            add(node("f2", null, "keep.txt", false, 5))
        }
        val removed = index.remove("d1")
        assertEquals(setOf("d1", "d2", "f1"), removed.map { it.id }.toSet())
        assertTrue(index.get("f2") != null)
        assertEquals(1, index.allNodes().size)
    }
}
