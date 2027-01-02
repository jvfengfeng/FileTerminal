/*
 * 分组选择对话框：小说 / 漫画 / 视频 内置查看器共用（勾选已有分组，或当场新建并勾选）。
 */

package me.zhanghai.android.files.ui.media

import me.zhanghai.android.files.library.MediaScanner
import me.zhanghai.android.files.vault.SecureDialogRules
import me.zhanghai.android.files.library.ListRowHeight
import me.zhanghai.android.files.library.ListTitleLines
import me.zhanghai.android.files.library.ListTitleFontSize
import me.zhanghai.android.files.library.SubtitleFontSize
import me.zhanghai.android.files.library.ListSpacing
import me.zhanghai.android.files.library.MediaLibraryAddResult
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.library.DialogText
import me.zhanghai.android.files.library.MediaGroup
import me.zhanghai.android.files.library.MediaCandidate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GroupPickerDialog(
    type: String,
    itemKey: String,
    itemTitle: String,
    onDismiss: () -> Unit,
    onSaved: (() -> Unit)? = null
) {
    val scope = MediaLibrary.keyScope(itemKey)
    val version by MediaLibrary.version.collectAsStateWithLifecycle()
    val groups = remember(version, type, scope) { MediaLibrary.groups(type, scope) }
    var checked by remember { mutableStateOf(MediaLibrary.itemGroupIds(itemKey, type, scope)) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        // 第193批：保险箱条目分组弹窗补防截屏（Dialog 窗口不继承宿主 FLAG_SECURE），本地条目不补
        properties = DialogProperties(securePolicy = if (SecureDialogRules.shouldSecureGroupDialog(scope)) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff),
        title = { Text(if (scope == MediaLibrary.SCOPE_VAULT) "加入保险箱分组" else "加入分组") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // 第334批：条目标题长名两行省略加宽上限，勾选行不被长标题挤压（标题权威数据不变）
                Text(
                    DialogText.longHintText334(itemTitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 560.dp)
                )
                Spacer(Modifier.height(8.dp))
                if (groups.isEmpty()) {
                    Text(
                        "还没有分组，可在下方新建；也可以直接点“保存”，仅加入媒体库而不分组。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "不勾选任何分组时，保存后仅加入媒体库（不进入分组）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                groups.forEach { group ->
                    val isChecked = group.id in checked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                checked = if (isChecked) checked - group.id else checked + group.id
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = {
                                checked = if (isChecked) checked - group.id else checked + group.id
                            }
                        )
                        Spacer(Modifier.width(4.dp))
                        // 第408批：行尾已选标记加条目数（与书架卡片共 N 本分工：选择器内快速分辨规模与已选）
                        Text(DialogText.ellipsizeOneLine(group.name), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        val state408 = DialogText.groupRowState408(isChecked)
                        if (state408.isNotEmpty()) {
                            Text(state408, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(DialogText.groupRowCount408(MediaLibrary.groupItems(group.id).size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // 第408批：新建分组名输入时分词内联错误（空名初始态不误报，重名与纯空白即时显形）
                val newGroupError408 = DialogText.newGroupNameError408(newName, groups.map { it.name })
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("新建分组") },
                    supportingText = {
                        if (newGroupError408 != null && newName.isNotBlank()) {
                            Text(newGroupError408)
                        }
                    },
                    isError = newGroupError408 != null && newName.isNotBlank(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    enabled = newName.isNotBlank() && newGroupError408 == null,
                    onClick = {
                        val created = MediaLibrary.createGroup(type, newName, scope)
                        if (created != null) {
                            checked = checked + created.id
                            newName = ""
                        }
                    }
                ) { Text("创建并勾选") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                MediaLibrary.setItemGroups(type, itemKey, itemTitle, checked, scope)
                onSaved?.invoke()
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 媒体库“添加到媒体库”：扫描当前作用域内同类型媒体文件，勾选后直接加入媒体库（不加入任何分组）。 */
@Composable
fun AddToLibraryDialog(
    type: String,
    scope: String,
    onDismiss: () -> Unit,
    onSaved: (MediaLibraryAddResult) -> Unit,
    listRowHeightIndex: Int = -1
) {
    val rowHeightIndex = if (listRowHeightIndex in ListRowHeight.LABELS.indices) listRowHeightIndex else ListRowHeight.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListRowHeight.PREF_KEY, ListRowHeight.DEFAULT_INDEX))
    val titleLines = ListTitleLines.linesOf(ListTitleLines.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListTitleLines.PREF_KEY, ListTitleLines.DEFAULT_INDEX)))
    val titleFontSizeIndex = ListTitleFontSize.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListTitleFontSize.PREF_KEY, ListTitleFontSize.DEFAULT_INDEX))
    val subtitleFontSizeIndex = SubtitleFontSize.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(SubtitleFontSize.PREF_KEY, SubtitleFontSize.DEFAULT_INDEX))
    val listSpacingDp = ListSpacing.dpOf(ListSpacing.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListSpacing.PREF_KEY, ListSpacing.DEFAULT_INDEX)))
    var loading by remember { mutableStateOf(true) }
    var candidates by remember { mutableStateOf<List<MediaCandidate>>(emptyList()) }
    val existing = remember(type, scope) {
        MediaLibrary.libraryItems(type, scope).associate { it.key to it.title }
    }
    var checked by remember(type, scope) { mutableStateOf(existing.keys) }
    var scanCancelFlag by remember(type, scope) { mutableStateOf(false) }
    var scanCancelled by remember(type, scope) { mutableStateOf(false) }
    // 第410批：与 AddToGroupDialog 共用同源进度计数（此前仅转圈无计数，扫到第几目录找到几项无从得知）
    var scanDirs by remember(type, scope) { mutableStateOf(0) }
    var scanFound by remember(type, scope) { mutableStateOf(0) }
    var scanRunId by remember(type, scope) { mutableStateOf(0) }
    val scanScope410 = rememberCoroutineScope()

    DisposableEffect(type, scope) { onDispose { scanCancelFlag = true } }
    LaunchedEffect(type, scope, scanRunId) {
        val outcome = withContext(Dispatchers.IO) {
            MediaScanner.scanOutcome(scope, type,
                onProgress = { d, f -> scanScope410.launch(Dispatchers.Main) { scanDirs = d; scanFound = f } },
                isCancelled = { scanCancelFlag })
        }
        if (!scanCancelFlag || outcome.cancelled) {
            candidates = outcome.results
            scanCancelled = outcome.cancelled
            loading = false
        }
    }

    val rows = remember(candidates, existing, type) {
        val map = LinkedHashMap<String, Pair<String, String>>()
        for ((key, title) in existing) map[key] = title to "已在媒体库中"
        for (c in candidates) map.putIfAbsent(c.key, c.title to c.subtitle)
        map.map { (key, v) -> MediaCandidate(key, type, v.first, v.second) }
    }

    val typeLabel = when (type) {
        MediaLibrary.TYPE_NOVEL -> "小说"
        MediaLibrary.TYPE_MANGA -> "漫画"
        MediaLibrary.TYPE_VIDEO -> "视频"
        MediaLibrary.TYPE_PDF -> "PDF"
        else -> "媒体"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // 第193批：保险箱作用域的添加到媒体库弹窗补防截屏，本地作用域不补
        properties = DialogProperties(securePolicy = if (SecureDialogRules.shouldSecureScopedDialog(scope)) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff),
        title = { Text("添加到媒体库") },
        text = {
            if (loading) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(DialogText.scanProgressLine458(typeLabel, scanDirs, scanFound, loading, scanCancelled))
                    }
                    TextButton(onClick = { scanCancelFlag = true }) { Text("取消扫描") }
                }
            } else if (rows.isEmpty()) {
                Column {
                    // 第410批：取消后无结果与扫完无结果同显没有找到易误读；先一行状态区分（文案走纯逻辑）
                    val cancelledLine410 = DialogText.scanCancelledLine410(scanCancelled)
                    if (cancelledLine410.isNotEmpty()) Text(cancelledLine410, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // 第600批：扫完真空也给重新扫描（新加入文件的场景不必关弹窗重开），取消态与410闸分工不变
                    if (DialogText.shouldShowRescan600(scanCancelled, loading)) {
                        TextButton(onClick = { scanCancelFlag = false; scanCancelled = false; scanDirs = 0; scanFound = 0; loading = true; scanRunId++ }) { Text("重新扫描") }
                    }
                    // 第334批：空候选长指引两行省略加宽上限，窄框不横溢（指引文案不变）
                    Text(DialogText.longHintText334("没有找到可添加的${typeLabel}文件。可在文件管理器中点文件右侧 ⋮ → “加入媒体库”。"), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp))
                }
            } else {
                Column {
                    // 第410批：取消后部分结果在列表顶部一行状态与完整结果可分，并给重新扫描入口（与取消扫描不同时在场）
                    val cancelledLine410 = DialogText.scanCancelledLine410(scanCancelled)
                    if (cancelledLine410.isNotEmpty()) Text(cancelledLine410, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (DialogText.shouldShowRescan410(scanCancelled, loading)) {
                        TextButton(onClick = { scanCancelFlag = false; scanCancelled = false; scanDirs = 0; scanFound = 0; loading = true; scanRunId++ }) { Text("重新扫描") }
                    }
                    Text(
                        "勾选要加入媒体库的内容（不加入任何分组，之后可在“未分组”里再加入分组）；已在媒体库中的项目会自动跳过，不会重复添加（" + DialogText.importSelectedLine458(checked.size, rows.size) + "）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        rows.forEachIndexed { rowIndex, row ->
                            val isChecked = row.key in checked
                            val toggle = {
                                checked = if (isChecked) checked - row.key else checked + row.key
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(ListRowHeight.rowDpOf(rowHeightIndex).dp)
                                    .clickable(onClick = toggle)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = isChecked, onCheckedChange = { toggle() })
                                Spacer(Modifier.width(4.dp))
                                MediaThumbnail(key = row.key, type = type, title = row.title, cornerRadius = 4.dp, modifier = Modifier.size(ListRowHeight.coverDpOf(rowHeightIndex).dp), showCoverTitle = false)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.title, fontSize = ListTitleFontSize.spOf(titleFontSizeIndex).sp, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        row.subtitle,
                                        fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (rowIndex < rows.lastIndex && listSpacingDp > 0) Spacer(Modifier.height(listSpacingDp.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && DialogText.importCanSave525(checked.size, rows.size),
                onClick = {
                    val picked = rows.filter { it.key in checked }
                        .map { it.key to (existing[it.key] ?: it.title) }
                    val result = MediaLibrary.addToLibrary(type, picked)
                    onSaved(result)
                    onDismiss()
                }
            ) { Text("加入媒体库") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 分组内“添加内容”：扫描当前作用域内同类型的媒体文件，勾选后整体保存为该分组条目。 */
@Composable
fun AddToGroupDialog(
    group: MediaGroup,
    onDismiss: () -> Unit,
    listRowHeightIndex: Int = -1
) {
    val rowHeightIndex = if (listRowHeightIndex in ListRowHeight.LABELS.indices) listRowHeightIndex else ListRowHeight.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListRowHeight.PREF_KEY, ListRowHeight.DEFAULT_INDEX))
    val titleLines = ListTitleLines.linesOf(ListTitleLines.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListTitleLines.PREF_KEY, ListTitleLines.DEFAULT_INDEX)))
    val titleFontSizeIndex = ListTitleFontSize.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListTitleFontSize.PREF_KEY, ListTitleFontSize.DEFAULT_INDEX))
    val subtitleFontSizeIndex = SubtitleFontSize.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(SubtitleFontSize.PREF_KEY, SubtitleFontSize.DEFAULT_INDEX))
    val listSpacingDp = ListSpacing.dpOf(ListSpacing.restoreIndex(LocalContext.current.getSharedPreferences("library_ui", Context.MODE_PRIVATE).getInt(ListSpacing.PREF_KEY, ListSpacing.DEFAULT_INDEX)))
    var loading by remember { mutableStateOf(true) }
    var candidates by remember { mutableStateOf<List<MediaCandidate>>(emptyList()) }
    val existing = remember(group.id) {
        MediaLibrary.groupItems(group.id).associate { it.key to it.title }
    }
    var checked by remember(group.id) { mutableStateOf(existing.keys) }
    var scanDirs by remember { mutableStateOf(0) }
    var scanFound by remember { mutableStateOf(0) }
    var scanCancelled by remember { mutableStateOf(false) }
    var scanCancelFlag by remember { mutableStateOf(false) }
    val scanScope = rememberCoroutineScope()
    // 第410批：重扫代次（取消后点重新扫描递增重跑 LaunchedEffect，完整扫描入口与取消扫描不同时在场）
    var scanRunId by remember(group.id) { mutableStateOf(0) }

    DisposableEffect(group.id) { onDispose { scanCancelFlag = true } }
    LaunchedEffect(group.id, scanRunId) {
        val outcome = withContext(Dispatchers.IO) {
            MediaScanner.scanOutcome(group.scope, group.type,
                onProgress = { d, f -> scanScope.launch(Dispatchers.Main) { scanDirs = d; scanFound = f } },
                isCancelled = { scanCancelFlag })
        }
        // 弹窗关闭（DisposableEffect 已置取消）时不要回写已销毁界面的状态；用户点「取消扫描」时正常填充部分结果
        if (!scanCancelFlag || outcome.cancelled) {
            candidates = outcome.results
            scanCancelled = outcome.cancelled
            loading = false
        }
    }

    val rows = remember(candidates, existing, group.type) {
        val map = LinkedHashMap<String, Pair<String, String>>()
        for ((key, title) in existing) map[key] = title to "已在分组中"
        for (c in candidates) map.putIfAbsent(c.key, c.title to c.subtitle)
        map.map { (key, v) -> MediaCandidate(key, group.type, v.first, v.second) }
    }

    val typeLabel = when (group.type) {
        MediaLibrary.TYPE_NOVEL -> "小说"
        MediaLibrary.TYPE_MANGA -> "漫画"
        MediaLibrary.TYPE_VIDEO -> "视频"
        MediaLibrary.TYPE_PDF -> "PDF"
        else -> "媒体"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // 第193批：保险箱分组的添加内容弹窗补防截屏，本地分组不补
        properties = DialogProperties(securePolicy = if (SecureDialogRules.shouldSecureScopedDialog(group.scope)) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff),
        // 第334批：标题组名后缀走纯逻辑同源（超 28 字截尾，长组名不撑框）
        title = { Text(DialogText.dialogTitleWithName("添加内容", group.name)) },
        text = {
            if (loading) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(DialogText.scanProgressLine458(typeLabel, scanDirs, scanFound, loading, scanCancelled))
                    }
                    TextButton(onClick = { scanCancelFlag = true }) { Text("取消扫描") }
                }
            } else if (rows.isEmpty()) {
                Column {
                    val cancelledLine410 = DialogText.scanCancelledLine410(scanCancelled)
                    if (cancelledLine410.isNotEmpty()) Text(cancelledLine410, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // 第600批：扫完真空也给重新扫描（新加入文件的场景不必关弹窗重开），取消态与410闸分工不变
                    if (DialogText.shouldShowRescan600(scanCancelled, loading)) {
                        TextButton(onClick = { scanCancelFlag = false; scanCancelled = false; scanDirs = 0; scanFound = 0; loading = true; scanRunId++ }) { Text("重新扫描") }
                    }
                    Text(DialogText.longHintText334("没有找到可添加的${typeLabel}文件。可在文件管理器中点文件右侧 ⋮ → “加入媒体库”，或在查看器里点“加入分组”。"), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 560.dp))
                }
            } else {
                Column {
                    val cancelledLine410 = DialogText.scanCancelledLine410(scanCancelled)
                    if (cancelledLine410.isNotEmpty()) Text(cancelledLine410, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (DialogText.shouldShowRescan410(scanCancelled, loading)) {
                        TextButton(onClick = { scanCancelFlag = false; scanCancelled = false; scanDirs = 0; scanFound = 0; loading = true; scanRunId++ }) { Text("重新扫描") }
                    }
                    Text(
                        DialogText.importSelectedLine458(checked.size, rows.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        rows.forEachIndexed { rowIndex, row ->
                            val isChecked = row.key in checked
                            val toggle = {
                                checked = if (isChecked) checked - row.key else checked + row.key
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(ListRowHeight.rowDpOf(rowHeightIndex).dp)
                                    .clickable(onClick = toggle)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = isChecked, onCheckedChange = { toggle() })
                                Spacer(Modifier.width(4.dp))
                                MediaThumbnail(key = row.key, type = group.type, title = row.title, cornerRadius = 4.dp, modifier = Modifier.size(ListRowHeight.coverDpOf(rowHeightIndex).dp), showCoverTitle = false)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.title, fontSize = ListTitleFontSize.spOf(titleFontSizeIndex).sp, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        row.subtitle,
                                        fontSize = SubtitleFontSize.spOf(subtitleFontSizeIndex).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (rowIndex < rows.lastIndex && listSpacingDp > 0) Spacer(Modifier.height(listSpacingDp.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && DialogText.importCanSave525(checked.size, rows.size),
                onClick = {
                    val picked = rows.filter { it.key in checked }
                        .map { it.key to (existing[it.key] ?: it.title) }
                    MediaLibrary.setGroupItems(group.id, picked)
                    onDismiss()
                }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
