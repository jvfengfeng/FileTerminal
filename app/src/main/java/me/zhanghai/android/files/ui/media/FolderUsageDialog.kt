package me.zhanghai.android.files.ui.media

import android.app.Dialog
import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.library.FolderUsage

/**
 * 文件夹占用分析弹窗（第 57 批）：后台递归统计（符号链接不跟随、无权子目录跳过计数），
 * 子项按大小降序排行并可下钻；扫描中显示已扫条目数并可取消。仅本地文件夹入口。
 */
object FolderUsageDialog {

    fun createDialog(context: Context, rootPath: String, rootName: String): Dialog {
        var job: Job? = null
        fun launchScan(
            path: String,
            name: String,
            onProgress: ((Int) -> Unit)?,
            onDone: (FolderUsage.Analysis?) -> Unit
        ): Job {
            val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.Main)
            return scope.launch {
                val result = withContext(Dispatchers.IO) {
                    FolderUsage.scan(path, name, onProgress = { v -> onProgress?.invoke(v) }) { job?.isCancelled == true }
                }
                onDone(result)
            }
        }
        val content: @Composable () -> Unit = {
            FolderUsageContent(rootPath, rootName, onJob = { job = it }, scan = ::launchScan)
        }
        val composeView = ComposeView(context)
        var ownerCtx: Context? = context
        while (ownerCtx is android.content.ContextWrapper && ownerCtx !is androidx.activity.ComponentActivity) {
            ownerCtx = (ownerCtx as android.content.ContextWrapper).baseContext
        }
        if (ownerCtx is androidx.activity.ComponentActivity) {
            composeView.setViewTreeLifecycleOwner(ownerCtx)
            composeView.setViewTreeSavedStateRegistryOwner(ownerCtx)
        }
        composeView.setContent { AppTheme { content() } }
        val dialog = AlertDialog.Builder(context)
            .setTitle("占用分析")
            .setView(composeView)
            .setNegativeButton(android.R.string.cancel) { _, _ -> job?.cancel() }
            .create()
        dialog.setOnDismissListener { job?.cancel() }
        return dialog
    }

    @Composable
    private fun FolderUsageContent(
        rootPath: String,
        rootName: String,
        onJob: (Job?) -> Unit,
        scan: (String, String, ((Int) -> Unit)?, (FolderUsage.Analysis?) -> Unit) -> Job
    ) {
        var analysis by remember { mutableStateOf<FolderUsage.Analysis?>(null) }
        var scanning by remember { mutableStateOf(true) }
        var visited by remember { mutableStateOf(0) }
        var errorText by remember { mutableStateOf<String?>(null) }
        var pathStack by remember { mutableStateOf(listOf(rootPath to rootName)) }

        fun start(path: String, name: String) {
            scanning = true
            visited = 0
            errorText = null
            val j = scan(path, name, { v -> visited = v }, { result ->
                scanning = false
                if (result == null) {
                    errorText = "扫描已取消"
                } else {
                    analysis = result
                }
            })
            onJob(j)
        }

        androidx.compose.runtime.LaunchedEffect(Unit) { start(rootPath, rootName) }

        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            if (scanning) {
                Row(modifier = Modifier.padding(vertical = 8.dp)) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("正在统计，已扫描 " + visited + " 项…", modifier = Modifier.semantics { contentDescription = FolderUsage.scanningContentDescription545(visited) })
                }
            } else if (errorText != null) {
                Text(errorText!!, modifier = Modifier.padding(vertical = 8.dp))
                Button(onClick = { val cur = pathStack.last(); start(cur.first, cur.second) }) { Text("重新扫描") }
            } else if (analysis != null) {
                val a = analysis!!
                Text(FolderUsage.summaryText(a.totalBytes, a.fileCount, a.dirCount, a.skippedDirs), modifier = Modifier.padding(vertical = 8.dp).semantics { contentDescription = FolderUsage.summaryContentDescription545(a.totalBytes, a.fileCount, a.dirCount, a.skippedDirs) })
                if (a.truncated) Text("条目过多，已截断统计。", modifier = Modifier.padding(vertical = 4.dp))
                if (pathStack.size > 1) {
                    TextButton(onClick = {
                        pathStack = pathStack.dropLast(1)
                        val prev = pathStack.last()
                        start(prev.first, prev.second)
                    }) { Text("← 返回上一级") }
                }
                if (a.children.isEmpty()) {
                    Text("该文件夹为空。", modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(a.children, key = { it.absolutePath }) { child ->
                            Column(modifier = Modifier.fillMaxWidth().clickable(enabled = child.isDirectory) {
                                pathStack = pathStack + (child.absolutePath to child.name)
                                start(child.absolutePath, child.name)
                            }.padding(vertical = 8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(child.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { contentDescription = FolderUsage.childLineContentDescription545(child.name, child.bytes, a.totalBytes, child.fileCount, child.dirCount) })
                                    Text(FolderUsage.sizeText(child.bytes))
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { FolderUsage.ratio(child.bytes, a.totalBytes) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(FolderUsage.percentText(child.bytes, a.totalBytes), modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
