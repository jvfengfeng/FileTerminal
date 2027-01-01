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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.filejob.FileJobService
import me.zhanghai.android.files.library.LargeFileCleaner
import me.zhanghai.android.files.library.TypedCleaner
import me.zhanghai.android.files.library.MediaSize
import me.zhanghai.android.files.library.CleanSummaryDedup
import java.io.File
import java8.nio.file.Paths

/** 大文件清理助手（第 65 批，本地侧）：扫描内部存储大文件，多选移入本地回收站（第 58 批），不直接永久删除。 */
class LargeFileCleanActivity : AppActivity() {
    companion object {
        fun createIntent(context: Context): Intent = Intent(context, LargeFileCleanActivity::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                LargeFileCleanRoot(onExit = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LargeFileCleanRoot(onExit: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var thresholdBytes by remember { mutableStateOf(LargeFileCleaner.THRESHOLD_100MB) }
    var candidates by remember { mutableStateOf<List<LargeFileCleaner.Candidate>>(emptyList()) }
    var scannedDirs by remember { mutableStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }

    fun notify(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun startScan() {
        scanJob?.cancel()
        scanning = true
        hasScanned = false
        scannedDirs = 0
        selected = emptySet()
        val threshold = thresholdBytes
        scanJob = scope.launch(Dispatchers.IO) {
            val out = ArrayList<LargeFileCleaner.Candidate>()
            var dirs = 0
            var cancelled = false
            try {
                val root = Environment.getExternalStorageDirectory()
                val stack = ArrayDeque<File>()
                stack.add(root)
                while (stack.isNotEmpty() && dirs < LargeFileCleaner.MAX_DIRS && out.size < LargeFileCleaner.MAX_RESULTS) {
                    if (scanJob?.isActive == false) { cancelled = true; break }
                    val dir = stack.removeLast()
                    dirs++
                    if (dirs % 50 == 0) {
                        withContext(Dispatchers.Main) { scannedDirs = dirs }
                    }
                    val children = dir.listFiles() ?: continue
                    for (f in children) {
                        val name = f.name
                        val isLink = try { java.nio.file.Files.isSymbolicLink(f.toPath()) } catch (e: Exception) { false }
                        val isDir = f.isDirectory
                        if (LargeFileCleaner.shouldSkip(name, isDir, isLink)) continue
                        if (isDir) {
                            stack.add(f)
                        } else {
                            val size = try { f.length() } catch (e: Exception) { 0L }
                            if (LargeFileCleaner.isLarge(size, threshold)) {
                                out.add(LargeFileCleaner.Candidate(f.absolutePath, name, size, f.lastModified()))
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // 扫描异常时保留已找到的部分结果，界面如实提示
            }
            val sorted = LargeFileCleaner.filterSort(out, threshold)
            withContext(Dispatchers.Main) {
                candidates = sorted
                scannedDirs = dirs
                scanning = false
                hasScanned = true
                if (cancelled) notify("扫描已取消，已找到 " + sorted.size + " 项")
                else notify("扫描完成，找到 " + sorted.size + " 项不小于 " + MediaSize.format(threshold))
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("按类型智能清理") },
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
                "仅扫描内部存储（跳过隐藏目录与 Android 目录）。选中后移入本地回收站，可在回收站恢复；不会直接永久删除。保险箱文件不在此范围内。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (opt in LargeFileCleaner.OPTIONS) {
                    TextButton(onClick = { thresholdBytes = opt.bytes }) {
                        Text((if (thresholdBytes == opt.bytes) "✓ " else "") + opt.label)
                    }
                }
            }
            if (scanning) {
                Text("扫描中…已访问 " + scannedDirs + " 个目录", modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
            Text(
                CleanSummaryDedup.topLine(candidates.count { it.path in selected }, LargeFileCleaner.selectedTotal(candidates, selected), candidates.size) { MediaSize.format(it) },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            val cleanGroups = remember(candidates, thresholdBytes) { TypedCleaner.groupsOf(candidates, thresholdBytes) }
            for (group in cleanGroups) {
                val groupPaths = TypedCleaner.groupPaths(group)
                val groupAllPicked = groupPaths.isNotEmpty() && selected.containsAll(groupPaths)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        selected = if (groupAllPicked) selected - groupPaths else selected + groupPaths
                    }.padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Checkbox(checked = groupAllPicked, onCheckedChange = { on -> selected = if (on) selected + groupPaths else selected - groupPaths })
                    Text(TypedCleaner.groupSummary(group, selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (cleanGroups.isNotEmpty()) {
                // 第244批：顶部行已报共 X 项，此处只报组数避免同数双显
                Text(CleanSummaryDedup.groupsLineGroupedOnly(cleanGroups.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            }
            if (candidates.isEmpty() && !scanning) {
                Text(CleanSummaryDedup.emptyLine(hasScanned, scanning), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(candidates, key = { it.path }) { cand ->
                        val checked = cand.path in selected
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable {
                                selected = if (checked) selected - cand.path else selected + cand.path
                            }.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { on -> selected = if (on) selected + cand.path else selected - cand.path })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cand.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(CleanSummaryDedup.displayPath454(cand.path, 56), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { contentDescription = cand.path }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(MediaSize.format(cand.size) + " · " + LargeFileCleaner.formatModified(cand.modifiedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { selected = candidates.map { it.path }.toSet() }) { Text("全选") }
                    TextButton(onClick = { selected = emptySet() }) { Text("取消全选") }
                    TextButton(onClick = { showTrashConfirm = true }) { Text("移入回收站") }
                }
            }
        }
    }

    if (showTrashConfirm) {
        val freetext = LargeFileCleaner.summary(candidates, selected)
        AlertDialog(
            onDismissRequest = { showTrashConfirm = false },
            title = { Text("移入回收站") },
            text = { Text(freetext + "。文件将移入本地回收站，30 天内可在回收站恢复；此处不直接永久删除。确定移入吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showTrashConfirm = false
                    val paths = candidates.filter { it.path in selected }.map { Paths.get(it.path) }
                    if (paths.isNotEmpty()) {
                        FileJobService.trash(paths, appContext)
                        notify("已移入回收站 " + paths.size + " 项，可释放 " + MediaSize.format(LargeFileCleaner.selectedTotal(candidates, selected)))
                        candidates = candidates.filter { it.path !in selected }
                        selected = emptySet()
                    }
                }) { Text("移入回收站", color = MaterialTheme.colorScheme.onSurface) }
            },
            dismissButton = { TextButton(onClick = { showTrashConfirm = false }) { Text("取消") } }
        )
    }
}
