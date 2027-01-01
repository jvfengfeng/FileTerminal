package me.zhanghai.android.files.ui.media

import android.app.Dialog
import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.android.files.core.ui.AppTheme
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.filelist.name
import me.zhanghai.android.files.library.A11yLabels
import me.zhanghai.android.files.library.BatchRename
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.provider.common.newDirectoryStream
import java8.nio.file.Files
import java8.nio.file.LinkOption
import java8.nio.file.Path
import java8.nio.file.StandardCopyOption

/**
 * 本地文件批量重命名弹窗（第 56 批）：多选模式顶栏/菜单进入，仅本地可写文件参与（只读/保险箱节点不参与）。
 * 三种模式：查找替换（可选是否含扩展名）、加前缀/后缀、序号重命名（基名+起始序号+补零位数）。
 * 实时预览旧名→新名；冲突策略二选一写清：冲突项标红并阻止整批执行（名称未变项不算冲突、自动跳过）。
 * 执行在后台逐项改名，报告成功/失败数与原因；每项失败不中断其余项。改名成功后同步媒体库 f: key（见 MediaLibrary.migrateLocalKey）。
 */
object BatchRenameDialog {

    /**
     * @param files 已选中的本地文件（调用方已过滤只读/非本地路径）。
     * @param onDone 执行结束后回调（主线程），供文件列表刷新。
     */
    fun createDialog(context: Context, files: List<FileItem>, onDone: (() -> Unit)? = null): Dialog {
        var dialogRef: Dialog? = null
        val composeView = ComposeView(context)
        // 让 ComposeView 认得宿主 Activity 的生命周期与保存状态注册表（弹窗窗口本身没有这些所有者）。
        var ownerCtx: Context? = context
        while (ownerCtx is android.content.ContextWrapper && ownerCtx !is androidx.activity.ComponentActivity) {
            ownerCtx = (ownerCtx as android.content.ContextWrapper).baseContext
        }
        if (ownerCtx is androidx.activity.ComponentActivity) {
            composeView.setViewTreeLifecycleOwner(ownerCtx)
            composeView.setViewTreeSavedStateRegistryOwner(ownerCtx)
        }
        composeView.setContent {
            AppTheme {
                BatchRenameContent(files = files, onDone = onDone, onDismiss = { dialogRef?.dismiss() })
            }
        }
        val dialog = AlertDialog.Builder(context)
            .setTitle("批量重命名（${files.size} 项）")
            .setView(composeView)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialogRef = dialog
        return dialog
    }

    @Composable
    private fun BatchRenameContent(files: List<FileItem>, onDone: (() -> Unit)?, onDismiss: () -> Unit) {
        var mode by remember { mutableStateOf(BatchRename.Mode.REPLACE) }
        var findText by remember { mutableStateOf("") }
        var replacementText by remember { mutableStateOf("") }
        var includeExtension by remember { mutableStateOf(true) }
        var prefix by remember { mutableStateOf("") }
        var suffix by remember { mutableStateOf("") }
        var baseName by remember { mutableStateOf("") }
        var startText by remember { mutableStateOf("1") }
        var digitsText by remember { mutableStateOf("2") }
        var busy by remember { mutableStateOf(false) }
        var resultText by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()

        val rule = BatchRename.Rule(
            mode = mode,
            findText = findText,
            replacementText = replacementText,
            includeExtension = includeExtension,
            prefix = prefix,
            suffix = suffix,
            baseName = baseName,
            // 第140批：起始/位数先经 normalizeSeq 钳制（超大输入 toIntOrNull 溢出为 null 回退默认亦安全）
            startIndex = BatchRename.normalizeSeq(startText.toIntOrNull() ?: 1, digitsText.toIntOrNull() ?: 2).first,
            digits = BatchRename.normalizeSeq(startText.toIntOrNull() ?: 1, digitsText.toIntOrNull() ?: 2).second
        )
        val dirKeys = files.map { it.path.parent?.toFile()?.absolutePath ?: "" }
        val oldNames = files.map { it.path.name }
        val existingByDir: Map<String, Set<String>> = remember(files) {
            val map = LinkedHashMap<String, MutableSet<String>>()
            for ((idx, f) in files.withIndex()) {
                val dir = dirKeys[idx]
                val parent = f.path.parent
                val names = mutableSetOf<String>()
                if (parent != null) {
                    runCatching {
                        parent.newDirectoryStream().use { directoryStream ->
                            for (child in directoryStream) names.add(child.fileName.toString())
                        }
                    }
                }
                map.getOrPut(dir) { mutableSetOf() }.addAll(names)
                map.getOrPut(dir) { mutableSetOf() }.add(f.path.name)
            }
            map
        }
        val plan = remember(rule, files) { BatchRename.buildPlan(oldNames, dirKeys, existingByDir, rule) }
        val hasConflict = BatchRename.hasBlockingConflict(plan)

        fun execute() {
            if (busy || hasConflict) return
            busy = true
            resultText = null
            scope.launch {
                val outcomes = withContext(Dispatchers.IO) { executeRenames(files, plan) }
                busy = false
                val succeeded = outcomes.count { it.second == null }
                val failures = outcomes.filter { it.second != null }.map { "「${it.first}」：${it.second}" }
                resultText = BatchRename.resultText(succeeded, failures)
                onDone?.invoke()
            }
        }

        // 第406批：外层纵滚——此前仅预览子列可滚，键盘弹起或小屏时规则区与执行按钮被遮不可达
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("冲突时标红并阻止整批执行；名称未变项将自动跳过。", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            ModeRow(label = "查找替换", selected = mode == BatchRename.Mode.REPLACE) { mode = BatchRename.Mode.REPLACE }
            ModeRow(label = "加前缀/后缀", selected = mode == BatchRename.Mode.AFFIX) { mode = BatchRename.Mode.AFFIX }
            ModeRow(label = "序号重命名", selected = mode == BatchRename.Mode.SEQUENCE) { mode = BatchRename.Mode.SEQUENCE }
            Spacer(Modifier.height(8.dp))
            when (mode) {
                BatchRename.Mode.REPLACE -> {
                    OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("查找") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(value = replacementText, onValueChange = { replacementText = it }, label = { Text("替换为") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = includeExtension, onCheckedChange = { includeExtension = it }, modifier = Modifier.semantics { stateDescription = A11yLabels.switchStateLabel("包含扩展名参与替换", includeExtension) })
                        Spacer(Modifier.width(8.dp))
                        Text("包含扩展名参与替换")
                    }
                }
                BatchRename.Mode.AFFIX -> {
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("前缀") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("后缀（扩展名前）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                BatchRename.Mode.SEQUENCE -> {
                    OutlinedTextField(value = baseName, onValueChange = { baseName = it }, label = { Text("基名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Row {
                        OutlinedTextField(value = startText, onValueChange = { startText = it.filter { c -> c.isDigit() } }, label = { Text("起始序号") }, singleLine = true, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(value = digitsText, onValueChange = { digitsText = it.filter { c -> c.isDigit() } }, label = { Text("位数（补零）") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("预览", style = MaterialTheme.typography.titleSmall)
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                for (entry in plan) {
                    val bad = entry.isConflict
                    Row(
                        modifier = Modifier.fillMaxWidth().background(if (bad) MaterialTheme.colorScheme.errorContainer else Color.Transparent).padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(DialogText.previewNameText(entry.oldName), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(" → ", style = MaterialTheme.typography.bodySmall)
                        Text(
                            // 第406批：未改行新名侧只显不变标记（与保险箱预览同口径），已改与冲突显截断新名
                            DialogText.previewNameText(BatchRename.previewNewText406(entry.oldName, entry.newName, entry.issue)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        if (entry.issue != null) {
                            Text("（${BatchRename.issueText(entry.issue)}）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (plan.isEmpty()) Text("没有可重命名的文件。", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(Modifier.width(8.dp))
                    Text("正在逐项改名…")
                }
            } else {
                Button(onClick = { execute() }, enabled = !hasConflict && plan.any { it.willRename }) {
                    Text("执行重命名")
                }
                // 第253批：顶部策略行与逐行冲突原因已承载冲突说明，底部不再第三次重复冲突脚注
                val conflictFooter = BatchRename.conflictFooterText(hasConflict)
                if (conflictFooter.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(conflictFooter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            if (resultText != null) {
                Spacer(Modifier.height(8.dp))
                Text(resultText!!, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }

    @Composable
    private fun ModeRow(label: String, selected: Boolean, onClick: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RadioButton(selected = selected, onClick = onClick)
            Text(label, modifier = Modifier.padding(start = 4.dp))
        }
    }

    /** 后台逐项改名：用 ATOMIC_MOVE 原子移动（与单文件 RenameFileJob 同口径）；单项失败收集原因后继续下一项。
     *  每项成功后同步媒体库 f: key。返回（旧名, 失败原因=null 表示成功）。名称未变项不在 map 中调用，直接跳过不计失败。 */
    private fun executeRenames(files: List<FileItem>, plan: List<BatchRename.PlanEntry>): List<Pair<String, String?>> {
        val out = mutableListOf<Pair<String, String?>>()
        for ((idx, entry) in plan.withIndex()) {
            if (!entry.willRename) continue
            val path: Path = files[idx].path
            val target = path.resolveSibling(entry.newName)
            try {
                Files.move(path, target, LinkOption.NOFOLLOW_LINKS, StandardCopyOption.ATOMIC_MOVE)
                runCatching { MediaLibrary.migrateLocalKey(path.toFile().absolutePath, target.toFile().absolutePath) }
                out.add(entry.oldName to null)
            } catch (e: Exception) {
                out.add(entry.oldName to (e.message ?: e.javaClass.simpleName))
            }
        }
        return out
    }
}
