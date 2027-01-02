package me.zhanghai.android.files.ui.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import me.zhanghai.android.files.library.DialogText
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.app.AppActivity
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.filejob.TrashStore
import me.zhanghai.android.files.library.CacheUsage
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.TrashRules
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 本地回收站页面（第 58 批）：列出条目，可恢复/彻底删除/清空；打开时自动清理超过 30 天的条目。 */
class TrashActivity : AppActivity() {
    companion object {
        fun createIntent(context: Context): Intent = Intent(context, TrashActivity::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                TrashRoot(onExit = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrashRoot(onExit: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var entries by remember { mutableStateOf<List<TrashRules.Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var pendingDelete by remember { mutableStateOf<TrashRules.Entry?>(null) }
    var showClearAll by remember { mutableStateOf(false) }

    fun notify(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun reload() {
        scope.launch {
            loading = true
            entries = withContext(Dispatchers.IO) {
                // 第196批：打开时一并执行容量淘汰（过期清理之外的总大小上限），避免长期存大文件无上限累积
                TrashStore.purgeExpired(appContext)
                TrashStore.enforceCapacity(appContext)
                TrashStore.listEntries(appContext)
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("回收站") },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        val isRtl354 = LocalLayoutDirection.current == LayoutDirection.Rtl
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.graphicsLayer { scaleX = DisplayScaleRules.mirrorScaleX354(isRtl354) })
                    }
                },
                actions = {
                    if (entries.isNotEmpty()) {
                        TextButton(onClick = { showClearAll = true }) { Text("清空全部") }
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
                "本地删除的文件会先进入回收站，30 天后自动清理；保险箱文件删除后不会进入这里。恢复后原路径自动生效，媒体库记录会重新可用。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (loading) {
                Text("正在加载…", modifier = Modifier.padding(16.dp))
            } else if (entries.isEmpty()) {
                Text("回收站是空的。", modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        TrashEntryRow(
                            entry = entry,
                            deletedAtText = if (entry.deletedAt > 0L) dateFormat.format(Date(entry.deletedAt)) else "未知时间",
                            onRestore = {
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { restoreEntry(appContext, entry) }
                                    reload()
                                    notify(result)
                                }
                            },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("彻底删除") },
            // 第585批：确认正文视觉走 337 截断保扩展（392 句式不变），读屏另以完整原名整句接管（与保险箱 550 同分工）
            text = { Text("确定删除“" + DialogText.confirmNameText337(entry.name) + "”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。", modifier = Modifier.semantics { contentDescription = TrashRules.purgeConfirmContentDescription585(entry.name) }) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { TrashStore.deleteEntry(appContext, entry) }
                        reload()
                        notify(if (ok) "已彻底删除" else "删除失败")
                    }
                }) { Text("彻底删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
    if (showClearAll) {
        AlertDialog(
            onDismissRequest = { showClearAll = false },
            title = { Text("清空回收站") },
            text = { Text(DialogText.dedupTitleFromBody("清空回收站", "确定清空回收站全部条目吗？清空后无法恢复。")) },
            confirmButton = {
                TextButton(onClick = {
                    showClearAll = false
                    scope.launch {
                        // 第196批：清空按逐项结果汇总，失败项如实提示仍在回收站（不假装全清）
                        val outcome = withContext(Dispatchers.IO) { TrashStore.clearAllOutcome(appContext) }
                        reload()
                        notify(TrashRules.clearSummary(outcome.first, outcome.second))
                    }
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearAll = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun TrashEntryRow(entry: TrashRules.Entry, deletedAtText: String, onRestore: () -> Unit, onDelete: () -> Unit) {
    // 第585批：行状态串先算后拼（行读屏与视觉状态行同源），原父目录完整值供行读屏（视觉仍走 339 中段省略）
    val statusText585 = TrashRules.deletedStatusText(deletedAtText, entry.isDirectory, entry.deletedAt, System.currentTimeMillis())
    val parentText585 = TrashRules.displayParentPath339(entry.originalPath)
    val rowDesc585 = TrashRules.rowContentDescription585(entry.name, entry.originalPath, statusText585)
    Column(modifier = Modifier.fillMaxWidth().semantics { contentDescription = rowDesc585 }.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                entry.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(CacheUsage.format(entry.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
        // 第244批：第二行只显原父目录（尾段文件名已在上一行标题，避免同名双显与长路径截尾丢名）
        Text(parentText585, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // 第244批：删除时间后并排剩余天数/过期标记（过期条目与未过期同形不可分的问题文字化）
            // 第392批：过期条目状态走主题 error 色提醒先清（纯判定同源），未过期与未知时间保 onSurface 不变；恢复钮与彻底删除钮分工不变
            Text(statusText585, style = MaterialTheme.typography.bodySmall, color = if (TrashRules.statusUsesError392(entry.deletedAt, System.currentTimeMillis())) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Row {
                // 第585批：两钮读屏补完整原名辨识对象（与保险箱 550 同口径，行 Column semantics 不 merge、双钮仍独立焦点）
                TextButton(onClick = onRestore, modifier = Modifier.semantics { contentDescription = TrashRules.restoreButtonContentDescription585(entry.name) }) {
                    Text("恢复")
                }
                TextButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = TrashRules.purgeButtonContentDescription585(entry.name) }) {
                    Text("彻底删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun restoreEntry(context: Context, entry: TrashRules.Entry): String {
    val payload = TrashStore.payload(context, entry)
    if (!payload.exists()) {
        TrashStore.deleteEntry(context, entry)
        return "恢复失败：回收站中的文件已丢失"
    }
    val original = File(entry.originalPath)
    val parent = original.parentFile
    if (parent == null) return "恢复失败：原路径无效"
    // 第226批：原父路径被普通文件占用时明确拦截（此前 mkdirs 静默失败后以移动错误上屏，用户无从得知父目录被占）。
    if (TrashRules.restoreParentBlocked(parent.exists(), parent.isDirectory)) {
        return "恢复失败：原父目录位置已被普通文件占用，请先移走该文件后重试"
    }
    if (!parent.exists() && !parent.mkdirs()) {
        return "恢复失败：无法重建原父目录"
    }
    val occupied = parent.listFiles()?.map { it.name }?.toSet() ?: emptySet()
    val targetName = TrashRules.restoreTargetName(entry.name, occupied)
    val target = File(parent, targetName)
    return try {
        moveFile(payload, target, entry.isDirectory)
        // 第282批：恢复改名时迁移媒体库本地键（原路径键会失效）；目标键已被占用或无条目时 migrateLocalKey 安全无操作，自定义标题由其内部保留
        if (targetName != entry.name) MediaLibrary.migrateLocalKey(entry.originalPath, target.absolutePath)
        TrashStore.deleteEntry(context, entry)
        if (targetName == entry.name) "已恢复“" + entry.name + "”" else "已恢复为“" + targetName + "”（原名已存在）"
    } catch (e: Exception) {
        "恢复失败：" + (e.message ?: "未知错误")
    }
}

private fun moveFile(source: File, target: File, isDirectory: Boolean) {
    // 第226批：目标复制未完成则丢弃残片（目标名为避让选出且此前不存在，回收站源副本未动，可重试）；
    // 复制已完整但清回收站源失败时不删目标，避免用户唯一完整副本丢失（下次恢复会因目标名已存在自动编号）。
    var copyCompleted = false
    try {
        if (!isDirectory) {
            if (!source.renameTo(target)) {
                source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                if (target.length() != source.length()) throw IllegalStateException("恢复复制校验失败")
                copyCompleted = true
                if (!source.delete()) throw IllegalStateException("恢复后删除回收站副本失败")
            } else {
                copyCompleted = true
            }
            return
        }
        if (!source.renameTo(target)) {
            copyTree(source, target)
            copyCompleted = true
            if (!TrashStore.deleteRecursively(source)) throw IllegalStateException("恢复后删除回收站副本失败")
        } else {
            copyCompleted = true
        }
    } finally {
        if (TrashRules.shouldDiscardRestoreRemnant(copyCompleted)) runCatching { TrashStore.deleteRecursively(target) }
    }
}

private fun copyTree(source: File, target: File) {
    if (source.isDirectory) {
        if (!target.exists()) target.mkdirs()
        source.listFiles()?.forEach { child -> copyTree(child, File(target, child.name)) }
    } else {
        target.parentFile?.mkdirs()
        source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        if (target.length() != source.length()) throw IllegalStateException("恢复复制校验失败")
    }
}
