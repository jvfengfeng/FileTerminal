/*
 * 保险箱内“移动到文件夹”对话框（支持单个或批量）：从保险箱根开始浏览子文件夹，选择目标后移动节点。
 * 不能移动到被选节点自身及其子目录；目标位置重名时由 VaultManager.moveMany 自动追加编号。
 */

package me.zhanghai.android.files.ui.vault

import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.vault.VaultManager
import me.zhanghai.android.files.vault.SecureDialogRules
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.unit.dp

@Composable
internal fun VaultMoveDialog(
    nodes: List<VaultNode>,
    onDismiss: () -> Unit,
    onMoved: (String) -> Unit
) {
    var currentDirId by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val trail = remember(currentDirId) { VaultManager.path(currentDirId) }
    // 被选节点自身及其所有后代文件夹都不可作为目标（防止把文件夹移入自身子树）
    val blockedIds = remember(nodes) {
        val result = mutableSetOf<String>()
        fun mark(id: String) {
            if (!result.add(id)) return
            VaultManager.listChildren(id).forEach { child -> mark(child.id) }
        }
        nodes.forEach { mark(it.id) }
        result
    }
    val folders = remember(currentDirId, blockedIds) {
        VaultManager.listChildren(currentDirId).filter { it.isDirectory && it.id !in blockedIds }
    }
    val atOriginal = nodes.isNotEmpty() && nodes.all { it.parentId == currentDirId }
    val targetLabel = trail.lastOrNull()?.name ?: "保险箱"
    val count = nodes.size

    AlertDialog(
        onDismissRequest = onDismiss,
        // 第193批：保险箱内移动弹窗恒补防截屏（内部使用 SecureDialogRules 恒真口径；Dialog 窗口不继承宿主防护）
        properties = DialogProperties(securePolicy = if (SecureDialogRules.shouldSecureVaultDialog()) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff),
        title = { Text("移动到文件夹") },
        text = {
            Column {
                Text(
                    if (count == 1) "将「${nodes[0].name}」移动到："
                    else "将选中的 $count 项移动到：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "保险箱" + if (trail.isEmpty()) "" else " / " + trail.joinToString(" / ") { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentDirId != null) {
                        TextButton(
                            onClick = {
                                val dirId = currentDirId
                                currentDirId = if (dirId == null) null else VaultManager.findNode(dirId)?.parentId
                                errorText = null
                            }
                        ) {
                            Text("上一级")
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (folders.isEmpty()) {
                    Text(
                        "此文件夹下没有可选的子文件夹" +
                            if (atOriginal) "（当前就是原文件夹，可点“上一级”或进入其他文件夹）" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            val childCount = remember(folder.id) { VaultManager.listChildren(folder.id).size }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentDirId = folder.id
                                        errorText = null
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (childCount > 0) "$childCount 项" else "空文件夹",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                if (errorText != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !atOriginal && count > 0,
                onClick = {
                    val result = VaultManager.moveMany(nodes.map { it.id }, currentDirId)
                    when {
                        result.failed -> errorText = "无法移动到该文件夹，请检查存储空间"
                        result.movedCount == 0 ->
                            errorText = if (result.skipped.isNotEmpty()) "所选项目已在当前文件夹" else "无法移动到该文件夹"
                        else -> {
                            val message = buildString {
                                append(
                                    if (count == 1) "已移动到「$targetLabel」"
                                    else "已将 ${result.movedCount} 项移动到「$targetLabel」"
                                )
                                if (result.skipped.isNotEmpty()) {
                                    append("，跳过 ${result.skipped.size} 项")
                                }
                            }
                            onMoved(message)
                            onDismiss()
                        }
                    }
                }
            ) { Text("移到这里") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
