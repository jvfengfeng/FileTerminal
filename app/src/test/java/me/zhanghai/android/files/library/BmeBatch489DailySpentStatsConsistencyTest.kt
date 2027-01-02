package me.zhanghai.android.files.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import me.zhanghai.android.files.core.content.VaultMetadataCipher
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 第489批：每日阅读时长与统计一致性复查（Robolectric JVM + 纯逻辑）。
 *  全程生产入口 MediaLibrary init/addToLibrary/addSpentMs/spentMsOf/dailySpentSnapshot/
 *  dailySpentForScope/setProgress/clearProgress/clearProgressForKeys/clearRecent/
 *  removeRecentWatched/clearRecentWatched/removeFromLibrary/importBackupData/backupSnapshot
 *  与纯逻辑 ReadingCalendar.normalize/accumulate/summary、SpentDaySplit.splitByDay、
 *  MediaLibraryQuery.clampSpentDelta/wallClockSpentMs/formatSpent/stats/entries、
 *  MediaLibraryOverviewCalc.compute、MonthlyReadingReport.reportOf 与 LibraryBackupMerge.merge。
 *  本批真 bug（以单测锁死）：
 *  1) setProgress 新进度行 spentMs 恒 0，与条目 spentMs 双轨（清进度或移除最近观看后新进度、漫画页速口径）。
 *  2) removeRecentWatched 只删进度与派生表、条目 spentMs 不回滚，统计页残留与日历脱钩。
 *  3) clearRecentWatched 批量版同上缺口。
 *  其余面锁死为既有口径：跨天回溯拆分、墙钟倍速折算、负增量与回拖归零、单次钳制、
 *  单日钳 24h、备份合并取大（第484批对账）、删除/移出清日历无幽灵、锁定态数值口径不变、
 *  总览总数与分项之和一致（未知类型 total 含未知项、spentMs 同源）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch489DailySpentStatsConsistencyTest {

    private val testKey = ByteArray(32) { (it * 17 + 3).toByte() }
    private val metaAad = "library-meta-v1".toByteArray()

    private class TestCipher(val key: ByteArray, val aad: ByteArray) : VaultMetadataCipher {
        override val unlocked = MutableStateFlow(false)
        override fun seal(plaintext: String): String? {
            if (!unlocked.value) return null
            val nonce = ByteArray(12) { (it + 2).toByte() }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            c.updateAAD(aad)
            return Base64.getEncoder().encodeToString(nonce + c.doFinal(plaintext.toByteArray(Charsets.UTF_8)))
        }
        override fun open(encoded: String): String? {
            if (!unlocked.value) return null
            return try {
                val bytes = Base64.getDecoder().decode(encoded)
                val dc = Cipher.getInstance("AES/GCM/NoPadding")
                dc.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, 0, 12))
                dc.updateAAD(aad)
                String(dc.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            } catch (e: Exception) { null }
        }
        override fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long { val b = input.readBytes(); val s = seal(String(b, Charsets.UTF_8)) ?: return -1L; val raw = Base64.getDecoder().decode(s); write(raw, 0, raw.size); return b.size.toLong() }
        override fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit) { val raw = input.readBytes(); val plain = open(Base64.getEncoder().encodeToString(raw)) ?: throw java.io.IOException("locked"); val b = plain.toByteArray(Charsets.UTF_8); write(b, 0, b.size) }
        override fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? { if (!unlocked.value) return null; val nonce = ByteArray(12) { (it + 4).toByte() }; val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.updateAAD(aad); return nonce + c.doFinal(data, offset, data.size) }
        override fun openChunk(sealed: ByteArray): ByteArray { if (!unlocked.value) throw java.io.IOException("locked"); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12)); c.updateAAD(aad); return c.doFinal(sealed, 12, sealed.size - 12) }
        fun lockNow() { unlocked.value = false }
        fun unlockNow() { unlocked.value = true }
    }

    @After fun tearDown() { VaultMetadataCiphers.cipher = null; VaultMetadataCiphers.onUnlocked = null; VaultMetadataCiphers.onLocked = null }

    private lateinit var context: Context
    private lateinit var cipher: TestCipher

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir?.deleteRecursively()
        File(context.filesDir, "library.json").parentFile.mkdirs()
        cipher = TestCipher(testKey, metaAad)
        VaultMetadataCiphers.cipher = cipher
        VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
        VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
        cipher.unlockNow()
        MediaLibrary.init(context)
    }

    private fun flushAndWait() {
        MediaLibrary.flush()
        val f = File(context.filesDir, "library.json")
        var before = if (f.exists()) f.lastModified() else 0L
        var spins = 0
        while (spins < 40) {
            spins++
            Thread.sleep(50L)
            val now = if (f.exists()) f.lastModified() else 0L
            if (now == before) break
            before = now
        }
    }

    private fun itemOf(key: String): MediaItem? =
        MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_LOCAL).firstOrNull { it.key == key }
            ?: MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_LOCAL).firstOrNull { it.key == key }
            ?: MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == key }
            ?: MediaLibrary.libraryItems(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == key }

    private fun todayKey(): String = ReadingCalendar.dayKeyToday()
@Test fun addSpentAccumulatesTotalAndDailySameDay() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/book489.txt", "时长书489"))
        // 手工核算：+10000 与 +5000 累计 15000；单次超限钳 60000；负增量与 0 增量归零不虚增
        assertEquals(10000L, MediaLibrary.addSpentMs("f:/book489.txt", 10000L))
        assertEquals(15000L, MediaLibrary.addSpentMs("f:/book489.txt", 5000L))
        assertEquals(15000L, MediaLibrary.addSpentMs("f:/book489.txt", -3000L))
        assertEquals(15000L, MediaLibrary.addSpentMs("f:/book489.txt", 0L))
        assertEquals(75000L, MediaLibrary.addSpentMs("f:/book489.txt", 999_999L))
        assertEquals(75000L, MediaLibrary.spentMsOf("f:/book489.txt"))
        // 每日表与条目总时长同日同源：today 合计 75000（10000+5000+60000，负与零不入账）
        val daily = MediaLibrary.dailySpentSnapshot("f:/book489.txt")
        assertEquals(75000L, daily[todayKey()] ?: 0L)
        assertEquals(75000L, daily.values.sum())
        // 作用域汇总仅数字：local 含该条目、vault 为空
        assertEquals(75000L, MediaLibrary.dailySpentForScope(MediaLibrary.SCOPE_LOCAL).values.sum())
        // 未登记 key：addSpentMs 只记日历不回写条目（调用方恒先登记），返回同口径累计
        assertEquals(3000L, MediaLibrary.addSpentMs("f:/ghost489.txt", 3000L))
        assertEquals(0L, MediaLibrary.spentMsOf("f:/ghost489.txt"))
        assertEquals(3000L, MediaLibrary.dailySpentSnapshot("f:/ghost489.txt")[todayKey()] ?: 0L)
        // 落盘重启后条目与日历同源恢复
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(75000L, MediaLibrary.spentMsOf("f:/book489.txt"))
        assertEquals(75000L, MediaLibrary.dailySpentSnapshot("f:/book489.txt").values.sum())
    }

    @Test fun crossDaySplitAndWallClockGuards() {
        // 墙钟口径（第216批）：位置增量除以倍速；回拖负增量归 0；异常倍速按 1 倍
        assertEquals(5000L, MediaLibraryQuery.wallClockSpentMs(10000L, 2.0f))
        assertEquals(20000L, MediaLibraryQuery.wallClockSpentMs(10000L, 0.5f))
        assertEquals(0L, MediaLibraryQuery.wallClockSpentMs(-5000L, 1.0f))
        assertEquals(7000L, MediaLibraryQuery.wallClockSpentMs(7000L, 0.0f))
        assertEquals(0L, MediaLibraryQuery.clampSpentDelta(-1L))
        assertEquals(60000L, MediaLibraryQuery.clampSpentDelta(61_000L))
        // 跨天回溯拆分（第164批）：记账时刻在次日 00:00:05、增量 10000ms 视为紧接之前发生——
        // 今天容纳 5000ms、昨天 5000ms（手工核算：05 秒入账点回溯 10 秒跨午夜各半）
        val midnight = SpentDaySplit.startOfDayMs(System.currentTimeMillis())
        val nowMs = midnight + 5000L
        val parts = SpentDaySplit.splitByDay(nowMs, 10000L)
        val todayEd = ReadingCalendar.todayEpochDay(nowMs)
        assertEquals(5000L, parts[todayEd] ?: 0L)
        assertEquals(5000L, parts[todayEd - 1L] ?: 0L)
        assertEquals(10000L, parts.values.sum())
        // 非正增量与零时刻返回空（时钟回拨/异常值守卫）
        assertTrue(SpentDaySplit.splitByDay(nowMs, 0L).isEmpty())
        assertTrue(SpentDaySplit.splitByDay(nowMs, -5L).isEmpty())
        assertTrue(SpentDaySplit.splitByDay(0L, 1000L).isEmpty())
        // ReadingCalendar 纯逻辑：非法日期与非正值丢弃、单日钳 24h（手工核算同第120批）
        val norm = ReadingCalendar.normalize(mapOf("2026-02-30" to 1000L, "2026-01-01" to -5L, "2026-01-02" to 100_000_000L))
        assertEquals(1, norm.size)
        assertEquals(ReadingCalendar.MAX_DAY_MS, norm["2026-01-02"])
        val acc = ReadingCalendar.accumulate(emptyMap(), "2026-01-01", 0L)
        assertTrue(acc.isEmpty())
        val accBad = ReadingCalendar.accumulate(emptyMap(), "2026-13-40", 1000L)
        assertTrue(accBad.isEmpty())
    }

    @Test fun setProgressCarriesItemSpentAndClearProgressLeavesDaily() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, "f:/vid489.mp4", "时长视频489"))
        MediaLibrary.setProgress("f:/vid489.mp4", MediaLibrary.TYPE_VIDEO, "时长视频489", 10000L, null, 100000L)
        assertEquals(10000L, MediaLibrary.addSpentMs("f:/vid489.mp4", 10000L))
        // 第489批 bug1：setProgress 重写进度行须携带条目累计（此前恒 0 双轨）
        MediaLibrary.setProgress("f:/vid489.mp4", MediaLibrary.TYPE_VIDEO, "时长视频489", 20000L, null, 100000L)
        assertEquals(10000L, MediaLibrary.getProgress("f:/vid489.mp4")!!.spentMs)
        assertEquals(10000L, MediaLibrary.spentMsOf("f:/vid489.mp4"))
        // 清进度：条目与进度累计同步回滚为 0（第216/485批），但日历按日不回滚（已发生时间不可抹）
        assertTrue(MediaLibrary.clearProgress("f:/vid489.mp4"))
        assertNull(MediaLibrary.getProgress("f:/vid489.mp4"))
        assertEquals(0L, MediaLibrary.spentMsOf("f:/vid489.mp4"))
        assertEquals(10000L, MediaLibrary.dailySpentSnapshot("f:/vid489.mp4").values.sum())
        // 清后重新播放形成新进度行：spentMs 与条目新累计同源（0 起），再记账后仍一致
        MediaLibrary.setProgress("f:/vid489.mp4", MediaLibrary.TYPE_VIDEO, "时长视频489", 5000L, null, 100000L)
        assertEquals(0L, MediaLibrary.getProgress("f:/vid489.mp4")!!.spentMs)
        assertEquals(4000L, MediaLibrary.addSpentMs("f:/vid489.mp4", 4000L))
        MediaLibrary.setProgress("f:/vid489.mp4", MediaLibrary.TYPE_VIDEO, "时长视频489", 9000L, null, 100000L)
        assertEquals(4000L, MediaLibrary.getProgress("f:/vid489.mp4")!!.spentMs)
        assertEquals(4000L, MediaLibrary.spentMsOf("f:/vid489.mp4"))
        // 日历累计为两次观看之和（10000+4000=14000），条目累计只计当前进度周期（4000）——口径差异为既有设计
        assertEquals(14000L, MediaLibrary.dailySpentSnapshot("f:/vid489.mp4").values.sum())
    }

    @Test fun removeRecentWatchedRollsBackSpentConsistently() {
        val key = "f:/vid489b.mp4"
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_VIDEO, key, "时长视频489B"))
        MediaLibrary.setProgress(key, MediaLibrary.TYPE_VIDEO, "时长视频489B", 30000L, null, 100000L)
        assertEquals(8000L, MediaLibrary.addSpentMs(key, 8000L))
        assertEquals(1, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        // 第489批 bug2：移出最近观看同清进度口径——进度与派生表删除、条目累计回滚、日历不回滚
        assertTrue(MediaLibrary.removeRecentWatched(key))
        assertNull(MediaLibrary.getProgress(key))
        assertEquals(0L, MediaLibrary.spentMsOf(key))
        assertEquals(8000L, MediaLibrary.dailySpentSnapshot(key).values.sum())
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        // 批量版同口径（bug3）：造第二条后整作用域清空，条目累计同步回滚、日历保留
        MediaLibrary.setProgress(key, MediaLibrary.TYPE_VIDEO, "时长视频489B", 10000L, null, 100000L)
        assertEquals(3000L, MediaLibrary.addSpentMs(key, 3000L))
        assertEquals(1, MediaLibrary.clearRecentWatched(MediaLibrary.SCOPE_LOCAL))
        assertEquals(0L, MediaLibrary.spentMsOf(key))
        assertEquals(11000L, MediaLibrary.dailySpentSnapshot(key).values.sum())
        // 重启后不由残留进度复活派生表，条目累计保持 0
        flushAndWait()
        MediaLibrary.init(context)
        assertEquals(0, MediaLibrary.recentWatchedOf(MediaLibrary.SCOPE_LOCAL).size)
        assertEquals(0L, MediaLibrary.spentMsOf(key))
        assertEquals(11000L, MediaLibrary.dailySpentSnapshot(key).values.sum())
        // clearRecent（按类型清最近浏览）同口径回滚条目累计、日历保留
        MediaLibrary.setProgress(key, MediaLibrary.TYPE_VIDEO, "时长视频489B", 5000L, null, 100000L)
        assertEquals(2000L, MediaLibrary.addSpentMs(key, 2000L))
        assertEquals(1, MediaLibrary.clearRecent(MediaLibrary.TYPE_VIDEO, MediaLibrary.SCOPE_LOCAL))
        assertEquals(0L, MediaLibrary.spentMsOf(key))
        assertEquals(13000L, MediaLibrary.dailySpentSnapshot(key).values.sum())
    }

    @Test fun backupMergeTakesMaxForSpentAndDailySameDay() {
        // 纯逻辑合并（手工核算）：同 key spentMs 取较大、按日同日取较大、异日并集、无条目 key 丢弃
        val curItem = MediaItem(key = "f:/bk489.txt", type = MediaLibrary.TYPE_NOVEL, title = "现库", addedAt = 1L, spentMs = 9000L)
        val incItem = MediaItem(key = "f:/bk489.txt", type = MediaLibrary.TYPE_NOVEL, title = "导入库", addedAt = 2L, spentMs = 4000L)
        val cur = LibraryBackupData(
            items = listOf(curItem), groups = emptyList(), progresses = emptyList(), titles = mapOf("f:/bk489.txt" to "现库"),
            dailySpent = mapOf("f:/bk489.txt" to mapOf("2026-01-01" to 9000L, "2026-01-02" to 1000L))
        )
        val inc = LibraryBackupData(
            items = listOf(incItem), groups = emptyList(), progresses = emptyList(), titles = mapOf("f:/bk489.txt" to "导入库"),
            dailySpent = mapOf(
                "f:/bk489.txt" to mapOf("2026-01-01" to 4000L, "2026-01-03" to 7000L),
                "f:/ghost489.txt" to mapOf("2026-01-01" to 5000L)
            )
        )
        val merged = LibraryBackupMerge.merge(cur, inc)
        val mItem = merged.items.first { it.key == "f:/bk489.txt" }
        assertEquals(9000L, mItem.spentMs)
        val mDaily = merged.dailySpent["f:/bk489.txt"] ?: emptyMap()
        assertEquals(9000L, mDaily["2026-01-01"])
        assertEquals(1000L, mDaily["2026-01-02"])
        assertEquals(7000L, mDaily["2026-01-03"])
        assertNull(merged.dailySpent["f:/ghost489.txt"])
        // 反向：导入 spentMs 较大时取导入值（取大不取新，与第484批 spentMs 口径一致）
        val inc2 = LibraryBackupData(
            items = listOf(incItem.copy(spentMs = 12000L)), groups = emptyList(), progresses = emptyList(),
            dailySpent = mapOf("f:/bk489.txt" to mapOf("2026-01-01" to 12000L))
        )
        val merged2 = LibraryBackupMerge.merge(cur, inc2)
        assertEquals(12000L, merged2.items.first { it.key == "f:/bk489.txt" }.spentMs)
        assertEquals(12000L, merged2.dailySpent["f:/bk489.txt"]!!["2026-01-01"])
        assertEquals(1000L, merged2.dailySpent["f:/bk489.txt"]!!["2026-01-02"])
        // 生产入口往返：导入后条目与日历同源、进度行 spentMs 对齐条目
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/bk489.txt", "现库"))
        assertEquals(9000L, MediaLibrary.addSpentMs("f:/bk489.txt", 9000L))
        MediaLibrary.setProgress("f:/bk489.txt", MediaLibrary.TYPE_NOVEL, "现库", 5L, null, 100L)
        val incoming = cur.copy(items = listOf(incItem.copy(spentMs = 4000L)), dailySpent = emptyMap())
        MediaLibrary.importBackupData(incoming)
        assertEquals(9000L, MediaLibrary.spentMsOf("f:/bk489.txt"))
        assertEquals(9000L, MediaLibrary.getProgress("f:/bk489.txt")!!.spentMs)
        assertEquals(9000L, MediaLibrary.dailySpentSnapshot("f:/bk489.txt").values.sum())
    }

    @Test fun deleteAndVaultLockStatsConsistentNoGhost() {
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "f:/del489.txt", "删条489"))
        assertEquals(6000L, MediaLibrary.addSpentMs("f:/del489.txt", 6000L))
        // 移出条目：条目与日历同清、统计日历汇总即时无残留（手工核算：sum 归零）
        assertEquals(1, MediaLibrary.removeFromLibrary(listOf("f:/del489.txt")))
        assertEquals(0L, MediaLibrary.spentMsOf("f:/del489.txt"))
        assertTrue(MediaLibrary.dailySpentSnapshot("f:/del489.txt").isEmpty())
        assertEquals(0L, MediaLibrary.dailySpentForScope(MediaLibrary.SCOPE_LOCAL).values.sum())
        // 保险箱条目：锁定态标题占位但数值口径不变（spentMs 与日历数字保留、仅数字不含标题）
        assertTrue(MediaLibrary.addToLibrary(MediaLibrary.TYPE_NOVEL, "v:n489", "秘密时长489"))
        assertEquals(5000L, MediaLibrary.addSpentMs("v:n489", 5000L))
        cipher.lockNow()
        VaultMetadataCiphers.notifyLocked()
        val lockedItem = MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).firstOrNull { it.key == "v:n489" }
        assertEquals("保险箱文件", lockedItem!!.title)
        assertEquals(5000L, MediaLibrary.spentMsOf("v:n489"))
        assertEquals(5000L, MediaLibrary.dailySpentSnapshot("v:n489").values.sum())
        assertEquals(5000L, MediaLibrary.dailySpentForScope(MediaLibrary.SCOPE_VAULT).values.sum())
        assertEquals(0L, MediaLibrary.dailySpentForScope(MediaLibrary.SCOPE_LOCAL).values.sum())
        cipher.unlockNow()
        VaultMetadataCiphers.notifyUnlocked()
        assertEquals("秘密时长489", MediaLibrary.libraryItems(MediaLibrary.TYPE_NOVEL, MediaLibrary.SCOPE_VAULT).first { it.key == "v:n489" }.title)
        assertEquals(5000L, MediaLibrary.spentMsOf("v:n489"))
        // 总览口径（手工核算）：四类分项 total 之和等于四类条目数；未知类型不入分项但 total 计入（第120批既有口径）
        val entries = listOf(
            MediaEntry(itemOf("v:n489")!!, null),
            MediaEntry(MediaItem(key = "f:/unk489", type = "other", title = "未知", addedAt = 0L, spentMs = 3000L), null),
            MediaEntry(MediaItem(key = "f:/v489.mp4", type = MediaLibrary.TYPE_VIDEO, title = "视频", addedAt = 0L, spentMs = 2000L), null)
        )
        val ov = MediaLibraryOverviewCalc.compute(entries)
        // total 含未知类型条目；四类分项和为 2（novel 1 + video 1），spentMs 总计 10000（5000+3000+2000），分项和 7000
        assertEquals(3, ov.total)
        assertEquals(2, ov.byType.sumOf { it.total })
        assertEquals(10000L, ov.spentMs)
        assertEquals(7000L, ov.byType.sumOf { it.spentMs })
        // MediaLibraryQuery.stats 累计时长与条目 spentMs 求和同源（手工核算 5000+3000+2000=10000）
        assertEquals(10000L, MediaLibraryQuery.stats(entries).totalSpentMs)
        // 月报与周汇总走同一 dailySpent 数字口径：今日与本周均含今日 5000（保险箱作用域）
        val vaultDaily = MediaLibrary.dailySpentForScope(MediaLibrary.SCOPE_VAULT)
        val todayEd = ReadingCalendar.todayEpochDay()
        val summary = ReadingCalendar.summary(vaultDaily, todayEd)
        assertEquals(5000L, summary.todayMs)
        assertEquals(5000L, summary.weekMs)
        val report = MonthlyReadingReport.reportOf(vaultDaily, todayEd)
        assertEquals(5000L, report.current.totalMs)
    }
}
