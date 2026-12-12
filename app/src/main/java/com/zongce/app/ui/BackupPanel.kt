// 全学年备份独立于填报导出，文件选择器由用户指定保存位置和恢复来源。
package com.zongce.app.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate

private val BackupState.panelTitle: String
    get() = when (this) {
        BackupState.Options, BackupState.Picking -> "备份与恢复"
        BackupState.Writing -> "正在备份所有学年"
        BackupState.Checking -> "正在检查备份"
        BackupState.Merging -> "正在恢复记录"
        is BackupState.Review -> "合并到本机？"
        is BackupState.Result -> title
    }

@Composable
internal fun BackupEntry(vm: BackupViewModel) {
    val state = vm.state
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        JicunRow(
            onClick = vm::open,
            modifier = Modifier.heightIn(min = Space.touch).semantics { role = Role.Button }
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Space.xs)
            ) {
                Text("备份与恢复", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state == BackupState.Options || state == BackupState.Picking) {
                        "换机或重装前，保存所有学年的材料"
                    } else state.panelTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                if (!vm.expanded && (state == BackupState.Writing || state == BackupState.Merging)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

// 启动器挂在页面上，列表项滚出屏幕时仍能接收系统选择器结果。
@Composable
internal fun BackupPanel(vm: BackupViewModel) {
    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { vm.onDocument(it, create = true) }
    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { vm.onDocument(it, create = false) }
    val activity = LocalContext.current as? Activity
    DisposableEffect(vm, activity) {
        onDispose { if (activity?.isChangingConfigurations != true) vm.leavePage() }
    }

    val state = vm.state
    if (!vm.expanded || state == BackupState.Picking) return
    AlertDialog(
        onDismissRequest = vm::dismiss,
        title = { Text(state.panelTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                when (state) {
                    BackupState.Options -> {
                        Text("备份包含所有学年的记录、原图和备注，保存为 .jicun 文件")
                        Text("填报用的 ZIP 无法恢复记录", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "备份文件未加密，请妥善保管，避免发给他人",
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Button(
                            onClick = { vm.pick { create.launch("暨存备份_${LocalDate.now()}.jicun") } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch)
                        ) { Text("创建备份") }
                        OutlinedButton(
                            onClick = { vm.pick { open.launch(arrayOf("*/*")) } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch)
                        ) { Text("从备份恢复") }
                    }
                    is BackupState.Review -> {
                        Text("将新增 ${state.summary.records} 条记录、${state.summary.photos} 张照片")
                        Text("将跳过 ${state.summary.skipped} 条重复记录，保留本机已有材料")
                    }
                    is BackupState.Result -> Text(state.message)
                    BackupState.Picking -> Unit
                    else -> LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            if (state is BackupState.Review) {
                Button(onClick = vm::confirm) { Text("确认合并") }
            } else {
                TextButton(onClick = vm::dismiss) {
                    Text(
                        when (state) {
                            BackupState.Writing, BackupState.Merging -> "收起"
                            is BackupState.Result -> "完成"
                            else -> "取消"
                        }
                    )
                }
            }
        },
        dismissButton = {
            if (state is BackupState.Review) {
                TextButton(onClick = vm::dismiss) { Text("取消") }
            }
        }
    )
}
