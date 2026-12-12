// 按学年导出填报包，空闲时也可从页尾备份或恢复全部学年的材料。
package com.zongce.app.ui

import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zongce.app.core.AcademicYear
import com.zongce.app.data.RecordWithPhotos
import com.zongce.app.export.ExportCheck
import com.zongce.app.export.ExportResult

@Composable
fun ExportScreen(
    vm: ExportViewModel,
    items: List<RecordWithPhotos>,
    onShareYear: (String) -> Unit,
    onShareReturned: () -> Unit,
    onResetExport: () -> Unit,
    onGoRecords: () -> Unit,
    onEditRecord: (Long) -> Unit
) {
    val context = LocalContext.current
    val state by vm.exportState.collectAsState()
    val shareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { onShareReturned() }

    val years = remember(items) { AcademicYear.yearsOf(items.map { it.record.awardDate }) }
    var selection by rememberSaveable { mutableStateOf(AcademicYear.targetLabel()) }
    val year = selection.takeIf { it in years } ?: years.first()
    val scope = remember(items, year) { ExportCheck.scope(items, year) }
    val current = state
    val backupVm = viewModel<BackupViewModel>()
    if (current is ExportState.Idle) BackupPanel(backupVm)
    val listState = rememberLazyListState()
    LaunchedEffect(current::class) { listState.scrollToItem(0) }

    // 从其他页面回来时若记录已经变化，旧的检查结果和确认按钮都要失效。
    val stale = current is ExportState.Review && current.scope != scope
    if (stale) LaunchedEffect(current) { onResetExport() }
    val openRecords = {
        onResetExport()
        onGoRecords()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.lg)
    ) {
        item {
            Text(
                "导出",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
        }
        if (current is ExportState.Idle || current is ExportState.Review) {
            item {
                DropdownField(
                    label = "目标评价学年",
                    value = year,
                    options = years,
                    onChange = { next ->
                        if (next != year) {
                            onResetExport()
                            selection = next
                        }
                    }
                )
            }
            item {
                val hint = when {
                    items.isEmpty() -> "先到记录页添加一份证明材料"
                    scope.items.isEmpty() -> "这个学年还没有记录，请选择其他学年"
                    else -> "按五育整理 JPG 照片，附上填报核对清单，一起打包为 ZIP"
                }
                ExportSummary("${scope.items.size} 条记录 · ${scope.photoCount} 张照片", hint)
            }
        }

        when (current) {
            ExportState.Idle -> {
                if (items.isEmpty()) {
                    item { ExportButton("前往记录", onClick = openRecords) }
                } else if (scope.items.isNotEmpty()) {
                    item {
                        ExportButton("检查并导出", Icons.Default.Archive) {
                            vm.checkBeforeExport(scope)
                        }
                    }
                }
                item { BackupEntry(backupVm) }
            }

            is ExportState.Review -> if (!stale) {
                item {
                    Text(
                        if (current.blocked) "先修改标记的问题" else "请核对以下提醒，可继续导出",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                items(current.issues) { issue ->
                    IssueRow(issue) {
                        onResetExport()
                        onEditRecord(issue.recordId)
                    }
                }
                if (!current.blocked) {
                    item { ExportButton("继续导出", Icons.Default.Archive, vm::confirmExport) }
                }
                item {
                    OutlinedButton(
                        onClick = openRecords,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch)
                    ) { Text("返回记录修改") }
                }
            }

            is ExportState.Checking -> item { ProgressCard(current.scope, done = null) }
            is ExportState.Exporting -> item { ProgressCard(current.scope, current.done) }

            is ExportState.Done -> {
                val result = current.result
                item {
                    ExportSummary(
                        "${current.targetYear} 学年已导出",
                        "${result.recordCount} 条记录 · ${result.photoCount} 张照片 · " +
                            "ZIP ${Formatter.formatFileSize(context, result.sizeBytes)}"
                    )
                }
                item {
                    ExportButton("分享材料包", Icons.Default.Share) {
                        val uri = FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", result.file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        onShareYear(current.targetYear)
                        shareLauncher.launch(Intent.createChooser(intent, "发送材料包到…"))
                    }
                }
                item { ExportBreakdown(result) }
                item {
                    OutlinedButton(
                        onClick = onResetExport,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch)
                    ) { Text("导出其他学年") }
                }
            }

            is ExportState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("导出失败\n${current.message}", modifier = Modifier.padding(Space.lg))
                    }
                }
                item { ExportButton("重新开始", onClick = onResetExport) }
            }
        }
    }
}

@Composable
private fun ExportSummary(title: String, detail: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ExportButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = Space.field)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Space.xl))
            Spacer(Modifier.width(Space.sm))
        }
        Text(label)
    }
}

@Composable
private fun IssueRow(issue: ExportCheck.Issue, onEdit: () -> Unit) {
    val blocked = issue.level == ExportCheck.Level.BLOCK
    val editable = issue.recordId != 0L
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (blocked) colors.errorContainer else colors.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        val action = if (editable) {
            Modifier.clickable(role = Role.Button, onClickLabel = "修改记录", onClick = onEdit)
        } else Modifier
        Row(
            modifier = action.heightIn(min = Space.touch).padding(Space.lg),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (blocked) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                contentDescription = if (blocked) "需要修改" else "提醒",
                modifier = Modifier.size(Space.xl)
            )
            Text(issue.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (editable) Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun ProgressCard(scope: ExportCheck.Scope, done: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        ExportSummary(
            "${scope.targetYear} 学年 · ${scope.items.size} 条记录",
            if (done == null) "正在检查字段和 ${scope.photoCount} 张照片"
            else "已处理 $done / ${scope.photoCount} 张照片"
        )
        if (done == null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(
                progress = { done.toFloat() / scope.photoCount.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExportBreakdown(result: ExportResult) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            Text("覆盖 ${result.wuyuCount} 育", style = MaterialTheme.typography.titleMedium)
            result.perWuyu.forEach { (wuyu, count) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(Space.sm).background(WuyuPalette.of(wuyu), CircleShape))
                    Spacer(Modifier.width(Space.sm))
                    Text(wuyu, modifier = Modifier.weight(1f))
                    Text("$count 条")
                }
            }
        }
    }
}
