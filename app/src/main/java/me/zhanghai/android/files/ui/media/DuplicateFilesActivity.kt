package me.zhanghai.android.files.ui.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import me.zhanghai.android.files.library.DisplayScaleRules
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.filejob.FileJobService
import me.zhanghai.android.files.library.CleanSummaryDedup
import me.zhanghai.android.files.library.DuplicateFiles
import me.zhanghai.android.files.library.MediaSize
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java8.nio.file.Paths

class DuplicateFilesActivity : AppActivity() {
    companion object {
        fun createIntent(context: Context): Intent = Intent(context, DuplicateFilesActivity::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                DuplicateFilesRoot(onExit = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DuplicateFilesRoot(onExit: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var groups by remember { mutableStateOf<List<DuplicateFiles.Group>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var scanning by remember { mutableStateOf(false) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var scannedDirs by remember { mutableStateOf(0) }
    var hashedFiles by remember { mutableStateOf(0) }
    var hasScanned by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }

    fun notify(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun startScan() {
        scanJob?.cancel()
        scanning = true
        hasScanned = false
        scannedDirs = 0
        hashedFiles = 0
        selected = emptySet()
        groups = emptyList()
        val jobRef = arrayOfNulls<Job>(1)
        val job = scope.launch(Dispatchers.IO) {
            var dirs = 0
            var hashed = 0
            var cancelled = false
            try {
                val root = Environment.getExternalStorageDirectory()
                val allFiles = ArrayList<DuplicateFiles.Entry>()
                val stack = ArrayDeque<File>()
                stack.add(root)
                while (stack.isNotEmpty() && dirs < DuplicateFiles.MAX_DIRS) {
                    if (jobRef[0]?.isActive == false) { cancelled = true; break }
                    val dir = stack.removeLast()
                    dirs++
                    if (dirs % 50 == 0) {
                        withContext(Dispatchers.Main) { scannedDirs = dirs }
                    }
                    val children = dir.listFiles() ?: continue
                    for (f in children) {
                        val name = f.name
                        val isLink = try { java.nio.file.Files.isSymbolicLink(f.toPath()) } catch (e: Exception) { false }
                        // 第232批：目录符号链接同样跳过（isDirectory 对链接目录为真，原跟随入栈会重复扫描同一子树致路径重复误报）
                        val isDir = f.isDirectory && !isLink
                        if (DuplicateFiles.shouldSkip(name, f.isDirectory, isLink)) continue
                        if (isDir) {
                            stack.add(f)
                        } else {
                            val size = try { f.length() } catch (e: Exception) { 0L }
                            if (size > 0L) {
                                allFiles.add(DuplicateFiles.Entry(f.absolutePath, name, size, f.lastModified(), ""))
                            }
                        }
                    }
                }
                // 第232批：硬链接同 inode 去重（同数据多路径仅留字典序首条），避免同 inode 路径被误报为可释放副本。
                val deduped = DuplicateFiles.dedupeHardlinks(allFiles) { entry ->
                    inodeKeyOf(File(entry.path))
                }
                val bySize = deduped.groupBy { it.size }
                val sameSize = deduped.filter { (bySize[it.size]?.size ?: 0) >= 2 }
                val confirmed = ArrayList<DuplicateFiles.Entry>()
                for (entry in sameSize) {
                    if (jobRef[0]?.isActive == false) { cancelled = true; break }
                    // 第232批：枚举到哈希之间源被改名/删除的整项跳过（旧路径哈希不代表当前文件）。
                    if (DuplicateFiles.isEntryPathStale(entry.path, File(entry.path).exists())) continue
                    val file = File(entry.path)
                    val sampleHash = sampleHash(file, entry.size)
                    if (sampleHash == null) continue
                    confirmed.add(entry.copy(fullHash = sampleHash))
                }
                val bySample = confirmed.groupBy { it.fullHash }
                val finalEntries = ArrayList<DuplicateFiles.Entry>()
                for ((sample, list) in bySample) {
                    if (list.size < 2) continue
                    for (entry in list) {
                        if (jobRef[0]?.isActive == false) { cancelled = true; break }
                        // 第232批：全哈希前同口径复检路径存活（样本到全哈希之间改名同样跳过）。
                        if (DuplicateFiles.isEntryPathStale(entry.path, File(entry.path).exists())) continue
                        hashed++
                        if (hashed % 20 == 0) {
                            val currentHashed = hashed
                            withContext(Dispatchers.Main) { hashedFiles = currentHashed }
                        }
                        // 第175批：全哈希读完字节数须与枚举长度一致才入组；
                        // 扫描中途文件被截断或增长时读出的字节数会对不上，避免错位误判为重复。
                        val checked = fullHashChecked(File(entry.path), entry.size)
                        if (checked != null) finalEntries.add(entry.copy(fullHash = checked))
                    }
                    if (cancelled) break
                }
                val found = DuplicateFiles.groups(finalEntries)
                withContext(Dispatchers.Main) {
                    groups = found
                    selected = DuplicateFiles.redundantPaths(found)
                    scannedDirs = dirs
                    hashedFiles = hashed
                    scanning = false
                    hasScanned = true
                    if (cancelled) notify("扫描已取消，找到 " + found.size + " 组重复文件")
                    else notify("扫描完成，找到 " + found.size + " 组重复文件")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    scanning = false
                    hasScanned = true
                    notify("扫描失败：" + (e.message ?: "未知错误"))
                }
            }
        }
        jobRef[0] = job
        scanJob = job
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("重复文件") },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                    }
                },
                actions = {
                    if (scanning) {
                        TextButton(onClick = { scanJob?.cancel() }) { Text("取消扫描") }
                    } else {
                        TextButton(onClick = { startScan() }) { Text("扫描") }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                "仅扫描内部存储，跳过隐藏目录、Android 目录和符号链接。先按大小分组，再抽样首尾块，最后全哈希确认。勾选的多余副本移入本地回收站，不直接删除。保险箱文件不参与。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (scanning) {
                Text(
                    "扫描中…已访问 " + scannedDirs + " 个目录，已校验 " + hashedFiles + " 个文件",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
            Text(
                DuplicateFiles.summary(groups, selected) + " · 共 " + groups.size + " 组",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (groups.isEmpty() && !scanning) {
                Text(if (hasScanned) "没有找到内容完全相同的重复文件。" else "点击顶部「扫描」开始。", modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(groups, key = { it.hash }) { group ->
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                CleanSummaryDedup.duplicateGroupHeadLine(group.size, group.count) { DuplicateFiles.formatSize(it) },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            for (entry in group.files) {
                                val isKeep = entry.path == group.keepPath
                                val checked = entry.path in selected
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable(enabled = !isKeep) {
                                        selected = if (checked) selected - entry.path else selected + entry.path
                                    }
                                ) {
                                    if (isKeep) {
                                        Spacer(modifier = Modifier.width(48.dp))
                                    } else {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { on ->
                                                selected = if (on) selected + entry.path else selected - entry.path
                                            }
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (isKeep) entry.name + "（保留）" else entry.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(CleanSummaryDedup.displayPath454(entry.path, 56), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { contentDescription = entry.path }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(DuplicateFiles.formatModified(entry.modifiedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { selected = DuplicateFiles.redundantPaths(groups) }) { Text("全选副本") }
                    TextButton(onClick = { selected = emptySet() }) { Text("取消全选") }
                    TextButton(onClick = { showTrashConfirm = true }) { Text("移入回收站") }
                }
            }
        }
    }

    if (showTrashConfirm) {
        val freetext = DuplicateFiles.summary(groups, selected)
        AlertDialog(
            onDismissRequest = { showTrashConfirm = false },
            title = { Text("移入回收站") },
            text = { Text(freetext + "。文件将移入本地回收站，30 天内可在回收站恢复；此处不直接永久删除。确定移入吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showTrashConfirm = false
                    val paths = groups.flatMap { it.files }
                        .filter { it.path in selected && it.path != groups.firstOrNull { g -> g.files.any { f -> f.path == it.path } }?.keepPath }
                        .map { Paths.get(it.path) }
                    if (paths.isNotEmpty()) {
                        val requestedPaths = paths.toList()
                        val requestedSet = requestedPaths.map { it.toString() }.toSet()
                        FileJobService.trash(requestedPaths, appContext)
                        // 第138批：Job 为异步 fire-and-forget（另起服务进程逐个移走），点击瞬间结果未知；
                        // 延时后按磁盘存在性复核：已不在原位=已移走（清出组并计入释放量），仍在原位=未移走
                        // （保留组内并保留勾选），文案明确已移/未移数，不再无条件报满额并整表清组。
                        // 延时只是等 Job 跑完的窗口而非同步保证——真未移走的项用户可见且可再点，宁可少报不可谎报。
                        val groupsSnapshot = groups
                        scope.launch(Dispatchers.IO) {
                            delay(1200)
                            val movedPaths: Set<String> = requestedSet.filter { p -> !File(p).exists() }.toSet()
                            val stayedPaths: Set<String> = requestedSet.filter { p -> File(p).exists() }.toSet()
                            val released = DuplicateFiles.reclaimableOf(groupsSnapshot, movedPaths)
                            withContext(Dispatchers.Main) {
                                notify(DuplicateFiles.trashResultText(movedPaths.size, requestedPaths.size) + "，可释放 " + MediaSize.format(released))
                                groups = groupsSnapshot.mapNotNull { group ->
                                    val remainingFiles = group.files.filter { it.path !in movedPaths }
                            if (remainingFiles.size < 2) null else {
                                val newKeep = DuplicateFiles.keepPathOf(remainingFiles) ?: remainingFiles.first().path
                                val redundant = remainingFiles.map { it.path }.filter { it != newKeep }
                                group.copy(
                                    files = remainingFiles,
                                    keepPath = newKeep,
                                    redundantPaths = redundant,
                                    reclaimableBytes = group.size * redundant.size.toLong()
                                )
                            }
                        }
                                selected = stayedPaths
                            }
                        }
                    }
                }) { Text("移入回收站") }
            },
            dismissButton = { TextButton(onClick = { showTrashConfirm = false }) { Text("取消") } }
        )
    }
}

// 第232批：硬链接 inode 键（设备号:inode 号），取不到为未知空串按独立文件处理（不合并去重）。
private fun inodeKeyOf(file: File): String {
    val path = file.toPath()
    val key = try { java.nio.file.Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java).fileKey() } catch (e: Exception) { null }
    return key?.toString().orEmpty()
}

private fun sampleHash(file: File, size: Long): String? {
    // 第138批：枚举时长度与样本时长度不一致（扫描中被改/截断/删除）整项跳过，
    // 避免拿旧大小做尾块 seek、与当前内容错位比对而误判重复。两路读取均在单次打开内完成，
    // 长度在打开前与读完后各测一次，任一不一致即放弃该项（返回 null 不入组）。
    if (size <= 0L) return null
    val openedLength = try { file.length() } catch (e: Exception) { -1L }
    if (!DuplicateFiles.sizeUnchanged(size, openedLength)) return null
    return try {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(size.toString().toByteArray(Charsets.UTF_8))
        val buffer = ByteArray(DuplicateFiles.SAMPLE_BLOCK_BYTES)
        java.io.RandomAccessFile(file, "r").use { channel ->
            for (range in DuplicateFiles.sampleRanges(size)) {
                channel.seek(range.first)
                var remaining = (range.last - range.first + 1L).toInt()
                var zeroReads = 0
                while (remaining > 0) {
                    val read = channel.read(buffer, 0, remaining)
                    if (read < 0) break
                    if (read == 0) {
                        zeroReads++
                        if (DuplicateFiles.shouldAbortZeroReads(zeroReads)) return null
                        continue
                    }
                    zeroReads = 0
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
                if (remaining > 0) return null
            }
        }
        val closedLength = try { file.length() } catch (e: Exception) { -1L }
        if (!DuplicateFiles.sizeUnchanged(size, closedLength)) null
        else digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    } catch (e: Exception) {
        null
    }
}

private fun fullHashChecked(file: File, expectedSize: Long): String? {
    // 第175批：返回（全部读完后的字节数与摘要）前校验长度；读字节数与枚举长度不一致整项跳过。
    // 读循环中途检查协程取消（jobRef 在外层候选循环已检查，此处补上单文件内部检查，
    // 大文件全哈希期间点取消能及时停）；读到 0 字节的流继续下一块而非当文件尾，
    // 与 FileHash.computeSha256 同口径，避免把截断内容误当完整文件。
    return try {
        if (expectedSize > 0L) {
            val openedLength = try { file.length() } catch (e: Exception) { -1L }
            if (!DuplicateFiles.sizeUnchanged(expectedSize, openedLength)) return null
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            var zeroReads = 0
            while (true) {
                if (Thread.currentThread().isInterrupted) return null
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) {
                    zeroReads++
                    if (DuplicateFiles.shouldAbortZeroReads(zeroReads)) return null
                    continue
                }
                zeroReads = 0
                digest.update(buffer, 0, read)
                done += read.toLong()
            }
        }
        if (!DuplicateFiles.fullReadConsistent(expectedSize, done)) null
        else digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
    } catch (e: Exception) {
        null
    }
}
