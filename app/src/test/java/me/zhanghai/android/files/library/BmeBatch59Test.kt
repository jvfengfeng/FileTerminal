package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.MangaPaging
import me.zhanghai.android.files.reader.MangaPreload
import me.zhanghai.android.files.vault.VaultBackupRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch59Test {

    private fun sha(bytes: ByteArray): String {
        // 独立实现（不依赖 Android 的 FileHash），与生产 MessageDigest 同口径
        val d = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(d.size * 2)
        for (b in d) sb.append(String.format(java.util.Locale.ROOT, "%02x", b.toInt() and 0xFF))
        return sb.toString()
    }

    private fun entry(path: String, content: String) =
        VaultBackupRules.EntryInfo(path, content.toByteArray(Charsets.UTF_8).size.toLong(), sha(content.toByteArray(Charsets.UTF_8)))

    private fun actual(path: String, content: String) =
        VaultBackupRules.ActualFile(path, content.toByteArray(Charsets.UTF_8).size.toLong(), sha(content.toByteArray(Charsets.UTF_8)))

    @Test fun backupManifestRoundTripAndCompareOk() {
        val files = listOf(
            entry(VaultBackupRules.HEADER_NAME, "{\"version\":1}"),
            entry(VaultBackupRules.INDEX_NAME, "INDEXBYTES"),
            entry("b/abc-123.bin", "BLOB")
        )
        val m = VaultBackupRules.Manifest(
            formatVersion = VaultBackupRules.FORMAT_VERSION,
            exportedAtMs = 1_700_000_000_000L,
            headerVersion = 1,
            totalSizeBytes = VaultBackupRules.totalSize(files),
            files = files
        )
        val parsed = VaultBackupRules.parseManifest(VaultBackupRules.manifestToJson(m))
        assertNotNull(parsed)
        assertEquals(m, parsed)
        assertTrue(VaultBackupRules.isSupportedFormat(parsed!!))
        assertTrue(VaultBackupRules.isSupportedHeaderVersion(parsed.headerVersion))
        val act = listOf(
            actual(VaultBackupRules.HEADER_NAME, "{\"version\":1}"),
            actual(VaultBackupRules.INDEX_NAME, "INDEXBYTES"),
            actual("b/abc-123.bin", "BLOB"),
            actual(VaultBackupRules.MANIFEST_NAME, VaultBackupRules.manifestToJson(m))
        )
        val res = VaultBackupRules.compareManifest(files, act, VaultBackupRules.totalSize(files))
        assertNull(res.problem)
        // 文案逐字（与实现 problemText 同口径）
        assertEquals("备份文件校验和不一致：index.bin", VaultBackupRules.problemText(VaultBackupRules.Problem.HASH_MISMATCH, "index.bin"))
    }

    @Test fun backupCompareFailures() {
        val files = listOf(entry(VaultBackupRules.HEADER_NAME, "H"), entry(VaultBackupRules.INDEX_NAME, "I"), entry("b/x.bin", "BLOB"))
        val base = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I"), actual("b/x.bin", "BLOB"))
        val total = VaultBackupRules.totalSize(files)
        // 校验和不符（同大小不同内容）
        val hashBad = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "J"), actual("b/x.bin", "BLOB"))
        assertEquals(VaultBackupRules.Problem.HASH_MISMATCH, VaultBackupRules.compareManifest(files, hashBad, total).problem)
        // 大小不符（优先于 hash）
        val sizeBad = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "II"), actual("b/x.bin", "BLOB"))
        assertEquals(VaultBackupRules.Problem.SIZE_MISMATCH, VaultBackupRules.compareManifest(files, sizeBad, total).problem)
        // 缺文件
        assertEquals(VaultBackupRules.Problem.MISSING_FILE, VaultBackupRules.compareManifest(files, base.dropLast(1), total).problem)
        // 缺必需文件（少了 index.bin 本身）
        val noIndex = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual("b/x.bin", "BLOB"))
        assertEquals(VaultBackupRules.Problem.MISSING_REQUIRED, VaultBackupRules.compareManifest(files, noIndex, total).problem)
        // 多文件
        val extra = base + actual("b/extra.bin", "E")
        assertEquals(VaultBackupRules.Problem.EXTRA_FILE, VaultBackupRules.compareManifest(files, extra, total).problem)
        // 总大小与清单不一致
        assertEquals(VaultBackupRules.Problem.TOTAL_MISMATCH, VaultBackupRules.compareManifest(files, base, total + 1L).problem)
        // 版本不支持
        val badFmt = VaultBackupRules.Manifest(formatVersion = 99, exportedAtMs = 1L, headerVersion = 1, totalSizeBytes = total, files = files)
        assertFalse(VaultBackupRules.isSupportedFormat(badFmt))
        assertFalse(VaultBackupRules.isSupportedHeaderVersion(2))
        assertTrue(VaultBackupRules.isSupportedHeaderVersion(VaultBackupRules.SUPPORTED_HEADER_VERSION))
        assertEquals(1, VaultBackupRules.SUPPORTED_HEADER_VERSION)
    }

    @Test fun backupTraversalAndAllowedPaths() {
        // 穿越/绝对/空/点段/反斜杠斜杠混用/驱动器
        val bad = listOf("../evil", "b/../../x.bin", "/etc/passwd", "", "  ", "b//x.bin", "b/./x.bin", "C:/evil", "b\\..\\x.bin")
        for (p in bad) {
            assertNull("expected unsafe: $p", VaultBackupRules.normalizeEntryPath(p))
            assertFalse("expected unsafe: $p", VaultBackupRules.isSafeEntryPath(p))
        }
        // 路径本身干净但不在备份允许集合内：normalize 通过、isAllowed 拒绝（清单比对回 TRAVERSAL）
        assertEquals("b/x.txt", VaultBackupRules.normalizeEntryPath("b/x.txt"))
        assertFalse(VaultBackupRules.isAllowedBackupPath("b/x.txt"))
        assertFalse(VaultBackupRules.isAllowedBackupPath("other/x.bin"))
        assertFalse(VaultBackupRules.isAllowedBackupPath("b/sub/x.bin"))
        // 合法规范（反斜杠归一为斜杠后在允许集合内）
        assertEquals("b/abc.bin", VaultBackupRules.normalizeEntryPath("b\\abc.bin"))
        assertEquals("vault.json", VaultBackupRules.normalizeEntryPath("vault.json/"))
        assertTrue(VaultBackupRules.isAllowedBackupPath("vault.json"))
        assertTrue(VaultBackupRules.isAllowedBackupPath("index.bin"))
        assertTrue(VaultBackupRules.isAllowedBackupPath("manifest.json"))
        assertTrue(VaultBackupRules.isAllowedBackupPath("b/9f8e-1234.bin"))
        assertFalse(VaultBackupRules.isAllowedBackupPath("b/x.txt"))
        assertFalse(VaultBackupRules.isAllowedBackupPath("b/.bin"))
        // 清单比对中清单内含穿越路径 → TRAVERSAL
        val files = listOf(entry(VaultBackupRules.HEADER_NAME, "H"), entry(VaultBackupRules.INDEX_NAME, "I"), VaultBackupRules.EntryInfo("../x.bin", 1L, sha("B".toByteArray())))
        val act = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I"))
        val res = VaultBackupRules.compareManifest(files, act, VaultBackupRules.totalSize(files))
        assertEquals(VaultBackupRules.Problem.TRAVERSAL, res.problem)
    }

    @Test fun backupManifestDamage() {
        assertNull(VaultBackupRules.parseManifest(null))
        assertNull(VaultBackupRules.parseManifest(""))
        assertNull(VaultBackupRules.parseManifest("not json"))
        assertNull(VaultBackupRules.parseManifest("{\"formatVersion\":1}")) // 缺 files
        val empty = VaultBackupRules.parseManifest(VaultBackupRules.manifestToJson(VaultBackupRules.Manifest(1, 5L, 1, 0L, emptyList())))
        assertNotNull(empty)
        assertEquals(0, empty!!.files.size)
        assertEquals(0L, empty.totalSizeBytes)
    }

    @Test fun mangaPreloadRanges() {
        // 单页：当前后 2 页，末页为空，跳页后按新 spread 重算
        assertEquals(listOf(1, 2), MangaPreload.pagesForPager(0, 1, 10, false))
        assertEquals(listOf(9), MangaPreload.pagesForPager(8, 1, 10, false))
        assertEquals(emptyList<Int>(), MangaPreload.pagesForPager(9, 1, 10, false))
        // 跳页到 spread 5（页 5）后范围变为 [6,7]，不含旧的 1,2
        assertEquals(listOf(6, 7), MangaPreload.pagesForPager(5, 1, 10, false))
        // 双页（含 coverAlone 配对口径，与 MangaPaging 一致）
        assertEquals(listOf(2, 3), MangaPreload.pagesForPager(0, 2, 10, false))
        assertEquals(listOf(1, 2), MangaPreload.pagesForPager(0, 2, 10, true))
        assertEquals(listOf(3, 4), MangaPreload.pagesForPager(1, 2, 10, true))
        assertEquals(emptyList<Int>(), MangaPreload.pagesForPager(4, 2, 10, false))
        // 奇数总页双页末跨页只有 1 页，spreadCount=5，当前 spread 3 的下一跨页为 [8]
        assertEquals(listOf(8), MangaPreload.pagesForPager(3, 2, 9, false))
        // 条漫：视口下方 3 页
        assertEquals(listOf(1, 2, 3), MangaPreload.pagesForStrip(0, 10))
        assertEquals(listOf(9), MangaPreload.pagesForStrip(8, 10))
        assertEquals(emptyList<Int>(), MangaPreload.pagesForStrip(9, 10))
        // 命中过滤：已在缓存中的跳过
        assertEquals(listOf(2), MangaPreload.missingPages(listOf(1, 2), setOf(1), 10))
        assertEquals(emptyList<Int>(), MangaPreload.missingPages(listOf(1, 2), setOf(1, 2), 10))
        assertEquals(MangaPaging.spreadCount(10, 2, true), 6)
    }

    @Test fun mangaPreloadLruEviction() {
        val sim = MangaPreload.LruSim(maxPages = 3, maxBytes = 100L)
        assertTrue(sim.put(0, 30L)); assertTrue(sim.put(1, 30L)); assertTrue(sim.put(2, 30L))
        assertEquals(listOf(0, 1, 2), sim.keysInLruOrder())
        // get 0 续命为最近使用
        assertEquals(30L, sim.get(0))
        assertEquals(listOf(1, 2, 0), sim.keysInLruOrder())
        // 加入 3：张数超限淘汰最久的 1（不是 0）
        assertTrue(sim.put(3, 30L))
        assertEquals(listOf(2, 0, 3), sim.keysInLruOrder())
        assertFalse(sim.contains(1))
        assertEquals(90L, sim.totalBytes())
        // 字节超限淘汰：再加一页 30 使总数 120 >100，淘汰最久的 2
        assertTrue(sim.put(4, 30L))
        assertEquals(listOf(0, 3, 4), sim.keysInLruOrder())
        assertFalse(sim.contains(2))
        // 单页超上限不缓存
        assertFalse(sim.put(9, 101L))
        assertFalse(sim.contains(9))
        assertEquals(listOf(0, 3, 4), sim.keysInLruOrder())
        // evictExcept 只留指定页（跳页后清掉过期预加载页）
        sim.evictExcept(setOf(3, 4))
        assertEquals(listOf(3, 4), sim.keysInLruOrder())
        sim.clear()
        assertEquals(0, sim.size())
        assertEquals(0L, sim.totalBytes())
        // 生产口径上限
        val prod = MangaPreload.newLruSim()
        assertEquals(MangaPreload.MAX_PAGES, prod.maxPages)
        assertEquals(MangaPreload.MAX_BYTES, prod.maxBytes)
    }

    @Test fun backupManifestExtraCases() {
        // 空校验和/非 hex 清单条目 -> HASH_MISMATCH（不与实际空串比对蒙混过关）
        val badShaFiles = listOf(
            entry(VaultBackupRules.HEADER_NAME, "H"),
            entry(VaultBackupRules.INDEX_NAME, "I"),
            VaultBackupRules.EntryInfo("b/x.bin", 4L, "")
        )
        val act = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I"), actual("b/x.bin", ""))
        assertEquals(VaultBackupRules.Problem.HASH_MISMATCH, VaultBackupRules.compareManifest(badShaFiles, act, VaultBackupRules.totalSize(badShaFiles)).problem)
        // 清单重复条目 -> MANIFEST_INVALID
        val dupFiles = listOf(
            entry(VaultBackupRules.HEADER_NAME, "H"),
            entry(VaultBackupRules.INDEX_NAME, "I"),
            entry(VaultBackupRules.INDEX_NAME, "I")
        )
        assertEquals(VaultBackupRules.Problem.MANIFEST_INVALID, VaultBackupRules.compareManifest(dupFiles, listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I")), VaultBackupRules.totalSize(dupFiles)).problem)
        // actual 重复 norm 路径 -> TRAVERSAL（先出现者占位、后出现者即判）
        val okFiles = listOf(entry(VaultBackupRules.HEADER_NAME, "H"), entry(VaultBackupRules.INDEX_NAME, "I"))
        val dupActual = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I"), actual(VaultBackupRules.INDEX_NAME, "I"))
        assertEquals(VaultBackupRules.Problem.TRAVERSAL, VaultBackupRules.compareManifest(okFiles, dupActual, VaultBackupRules.totalSize(okFiles)).problem)
        // actual 中含清单外穿越路径（规范化失败）-> TRAVERSAL
        val evilActual = listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I"), VaultBackupRules.ActualFile("../evil.bin", 1L, sha("E".toByteArray())))
        assertEquals(VaultBackupRules.Problem.TRAVERSAL, VaultBackupRules.compareManifest(okFiles, evilActual, VaultBackupRules.totalSize(okFiles)).problem)
        // isSha256Hex 口径
        assertTrue(VaultBackupRules.isSha256Hex(sha("abc".toByteArray())))
        assertFalse(VaultBackupRules.isSha256Hex(""))
        assertFalse(VaultBackupRules.isSha256Hex("xyz"))
        assertFalse(VaultBackupRules.isSha256Hex(sha("abc".toByteArray()).dropLast(1)))
        // 大小写不敏感比对：清单大写 hex 与实际小写视为一致
        val upperFiles = listOf(
            VaultBackupRules.EntryInfo(VaultBackupRules.HEADER_NAME, 1L, sha("H".toByteArray()).uppercase(java.util.Locale.ROOT)),
            VaultBackupRules.EntryInfo(VaultBackupRules.INDEX_NAME, 1L, sha("I".toByteArray()).uppercase(java.util.Locale.ROOT))
        )
        assertNull(VaultBackupRules.compareManifest(upperFiles, listOf(actual(VaultBackupRules.HEADER_NAME, "H"), actual(VaultBackupRules.INDEX_NAME, "I")), 2L).problem)
        // 条漫跳页后范围不含旧页：firstVisible=5 时为 [6,7,8]
        assertEquals(listOf(6, 7, 8), MangaPreload.pagesForStrip(5, 20))
        // 单页跳页到末页前一页只剩 1 页，不越界
        assertEquals(listOf(19), MangaPreload.pagesForPager(18, 1, 20, false))
        // LRU 同页重复 put 不翻倍计数、get 续命后淘汰顺序
        val sim2 = MangaPreload.LruSim(maxPages = 2, maxBytes = 100L)
        assertTrue(sim2.put(0, 40L)); assertTrue(sim2.put(0, 40L))
        assertEquals(1, sim2.size()); assertEquals(40L, sim2.totalBytes())
        assertTrue(sim2.put(1, 40L)); assertEquals(40L, sim2.get(0))
        assertTrue(sim2.put(2, 40L))
        assertEquals(listOf(0, 2), sim2.keysInLruOrder())
    }

}
