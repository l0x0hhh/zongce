// 按学年汇总五育、按记录懒加载，确认删除时只使用当前学年仍可见的选择。
package com.zongce.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import com.zongce.app.core.AcademicYear
import com.zongce.app.data.RecordWithPhotos
import com.zongce.app.data.WUYU_LIST

@Composable
fun AchievementScreen(
    items: List<RecordWithPhotos>,
    vm: RecordViewModel,
    requestedYear: String? = null,
    onYearRequestConsumed: (String) -> Unit = {},
    onOpenRecord: (Long) -> Unit,
    onAddRecord: () -> Unit
) {
    val years = remember(items) { AcademicYear.yearsOf(items.map { it.record.awardDate }) }
    // 学年选择器始终包含当前学年，统计时只计算实际有记录的学年。
    val populatedYears = remember(items) {
        val current = AcademicYear.LABEL
        if (items.any { AcademicYear.belongsTo(it.record.awardDate, current) }) years.size
        else years.size - 1
    }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var selectionRevision by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    // 组件的一次性请求优先于偏好，但查库期间用户手动选过的学年优先。
    LaunchedEffect(requestedYear) {
        if (requestedYear == null && selectedYear != null) return@LaunchedEffect
        val revision = selectionRevision
        val initial = vm.initialAchievementYear(requestedYear)
        if (selectionRevision == revision && (requestedYear != null || selectedYear == null)) {
            selectedYear = initial
            if (requestedYear != null) {
                vm.exitSelectionMode()
                vm.saveAchievementYear(initial)
                listState.requestScrollToItem(0)
            }
        }
        requestedYear?.let(onYearRequestConsumed)
    }

    // Room 首帧可能为空，读回初值前不做回落。
    LaunchedEffect(years) {
        val current = selectedYear ?: return@LaunchedEffect
        if (current !in years) {
            vm.exitSelectionMode()
            selectedYear = years.firstOrNull() ?: AcademicYear.LABEL
        }
    }

    val year = selectedYear ?: AcademicYear.LABEL
    val ofYear = remember(items, year) {
        AcademicYear.inYear(items, year) { it.record.awardDate }
            .sortedByDescending { it.record.awardDate }
    }
    val selectionMode by vm.selectionMode.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()
    val deleting by vm.deleting.collectAsState()

    // 保留同学年切页前的勾选，排除已删除或移到其他学年的记录。
    val yearIds = remember(ofYear, selectionMode) {
        if (selectionMode) ofYear.mapTo(linkedSetOf<Long>()) { it.record.id } else emptySet()
    }
    val checked = remember(yearIds, selectedIds) { selectedIds.intersect(yearIds) }
    var confirmDelete by remember(year, ofYear, checked) { mutableStateOf(false) }
    LaunchedEffect(selectionMode, selectedYear, ofYear.isEmpty()) {
        if (selectionMode && selectedYear != null && ofYear.isEmpty()) vm.exitSelectionMode()
    }
    BackHandler(enabled = selectionMode) { if (!deleting) vm.exitSelectionMode() }

    // 操作条由内容决定高度，列表占剩余空间，放大字体也不会盖住最后一条记录。
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.lg)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = Space.lg),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "成果",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.semantics { heading() }
                        )
                        if (populatedYears > 1) {
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                "共 ${items.size} 条记录 · 跨 $populatedYears 个学年",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (ofYear.isNotEmpty() && !selectionMode) {
                        TextButton(
                            onClick = vm::enterSelectionMode,
                            enabled = !deleting && selectedYear != null
                        ) { Text("选择") }
                    }
                }
            }
            item {
                YearPicker(years, year) { next ->
                    selectionRevision++
                    if (next != year) vm.clearSelection()
                    selectedYear = next
                    vm.saveAchievementYear(next)
                }
            }
            if (ofYear.isEmpty()) {
                item { EmptyYear(year, onAddRecord) }
            } else {
                item { YearSummary(ofYear) }
                itemsIndexed(
                    items = ofYear,
                    key = { _, item -> item.record.id },
                    contentType = { _, _ -> "achievement" }
                ) { index, item ->
                    val id = item.record.id
                    GroupedRow(index, ofYear.lastIndex) {
                        RecordRow(item, selectionMode, id in checked) {
                            if (selectionMode) vm.toggleSelected(id) else onOpenRecord(id)
                        }
                    }
                }
            }
        }
        if (selectionMode && yearIds.isNotEmpty() && selectedYear != null) {
            val allChecked = checked.size == yearIds.size
            SelectionBar(
                selectedCount = checked.size,
                allChecked = allChecked,
                deleting = deleting,
                onCancel = vm::exitSelectionMode,
                onToggleAll = {
                    if (allChecked) vm.clearSelection() else vm.selectAll(yearIds.toList())
                },
                onDelete = { confirmDelete = true }
            )
        }
    }

    if (confirmDelete && checked.isNotEmpty()) {
        val photoCount = ofYear.sumOf { if (it.record.id in checked) it.photos.size else 0 }
        DeleteConfirmDialog(
            year = year,
            recordCount = checked.size,
            photoCount = photoCount,
            deleting = deleting,
            onConfirm = { vm.deleteSelected(checked.toList()) },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun YearPicker(years: List<String>, year: String, onSelect: (String) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(years, year) {
        val index = years.indexOf(year)
        if (index >= 0) state.scrollToItem(index)
    }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.lg).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        items(years, key = { it }) { option ->
            JicunChip(text = option, selected = option == year, onClick = { onSelect(option) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionBar(
    selectedCount: Int,
    allChecked: Boolean,
    deleting: Boolean,
    onCancel: () -> Unit,
    onToggleAll: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(horizontal = Space.page, vertical = Space.sm).fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(Space.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Space.xs)
        ) {
            TextButton(onClick = onCancel, enabled = !deleting) { Text("取消") }
            TextButton(onClick = onToggleAll, enabled = !deleting) {
                Text(if (allChecked) "取消全选" else "全选")
            }
            Button(
                onClick = onDelete,
                enabled = selectedCount > 0 && !deleting,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text(if (selectedCount == 0) "删除" else "删除 $selectedCount 条") }
        }
    }
}

@Composable
private fun DeleteConfirmDialog(
    year: String,
    recordCount: Int,
    photoCount: Int,
    deleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text("删除这 $recordCount 条记录？") },
        text = { Text("$year 学年选中的记录和 $photoCount 张照片会一起删除，无法恢复") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !deleting,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                if (deleting) {
                    CircularProgressIndicator(modifier = Modifier.size(Space.xl), color = MaterialTheme.colorScheme.onError)
                } else {
                    Text("删除")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !deleting) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YearSummary(records: List<RecordWithPhotos>) {
    val counts = remember(records) { records.groupingBy { it.record.wuyu }.eachCount() }
    val categories = WUYU_LIST.filter { it in counts }
    val unclassified = records.size - categories.sumOf { counts.getValue(it) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.lg)
    ) {
        Column(
            modifier = Modifier.padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            Text(
                "${records.size} 条成果 · 覆盖 ${categories.size} 育",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                categories.forEach { wuyu ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WuyuDot(wuyu)
                        Text("$wuyu ${counts.getValue(wuyu)} 条", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (unclassified > 0) Text("未分类 $unclassified 条", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WuyuDot(wuyu: String) {
    Box(Modifier.size(Space.sm).background(WuyuPalette.of(wuyu), CircleShape))
}

@Composable
private fun RecordRow(
    item: RecordWithPhotos,
    selectionMode: Boolean,
    checked: Boolean,
    onClick: () -> Unit
) {
    val record = item.record
    JicunRow(
        onClick = onClick,
        modifier = Modifier.semantics {
            if (selectionMode) {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
            } else {
                role = Role.Button
            }
        }
    ) {
        if (selectionMode) {
            Checkbox(checked = checked, onCheckedChange = null)
            Spacer(Modifier.width(Space.sm))
        }
        WuyuDot(record.wuyu)
        Spacer(Modifier.width(Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(record.awardName.ifBlank { "未填写获奖名称" }, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(Space.xxs))
            Text(
                listOfNotNull(
                    record.wuyu.ifBlank { "未分类" },
                    record.awardDate.ifBlank { "未填写时间" },
                    record.grade.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!selectionMode) {
            Spacer(Modifier.width(Space.sm))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Space.xl)
            )
        }
    }
}

@Composable
private fun EmptyYear(year: String, onAddRecord: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Space.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Space.xxxl)
            )
            Text("$year 学年还没有记录", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            Text(
                "记录会按证书上的获奖时间归入相应学年",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onAddRecord) { Text("新增记录") }
        }
    }
}
