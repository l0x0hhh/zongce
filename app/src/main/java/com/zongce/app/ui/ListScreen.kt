// 按关键词、五育与待补充状态组合检索，返回列表时保留搜索和滚动位置。
package com.zongce.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.zongce.app.data.RecordSearch
import com.zongce.app.data.RecordWithPhotos
import java.io.File

@Composable
fun ListScreen(
    items: List<RecordWithPhotos>,
    vm: RecordViewModel,
    onGoCapture: () -> Unit,
    onEdit: (Long) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var onlyIncomplete by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RecordWithPhotos?>(null) }
    val search = remember(items) { RecordSearch(items) }
    val shown = remember(search, query, category, onlyIncomplete) {
        search.find(query, category, onlyIncomplete)
    }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    val filtering = query.isNotBlank() || category != null || onlyIncomplete
    LaunchedEffect(items) {
        if (items.isNotEmpty() && search.incompleteCount == 0) onlyIncomplete = false
    }

    fun reset() {
        query = ""
        category = null
        onlyIncomplete = false
        focus.clearFocus()
        listState.requestScrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.lg)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = Space.md).heightIn(min = Space.touch)
            ) {
                Text(
                    "记录",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                if (filtering) {
                    TextButton(onClick = ::reset) { Text("清空筛选") }
                }
            }
        }
        if (items.isNotEmpty()) {
            item {
                RecordSearchField(query) {
                    query = it
                    listState.requestScrollToItem(0)
                }
                Spacer(Modifier.height(Space.md))
                CategoryPicker(
                    selected = category ?: "全部",
                    onSelect = { category = it.takeUnless { label -> label == "全部" } },
                    includeAll = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (filtering) "找到 ${shown.size} 条" else "共 ${items.size} 条",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (search.incompleteCount > 0) {
                        Row(
                            modifier = Modifier.toggleable(
                                value = onlyIncomplete,
                                role = Role.Checkbox,
                                onValueChange = { onlyIncomplete = it }
                            ).heightIn(min = Space.touch),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = onlyIncomplete, onCheckedChange = null)
                            Spacer(Modifier.width(Space.xs))
                            Text("只看待补充", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (shown.isEmpty()) {
            item {
                val firstUse = items.isEmpty()
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Space.xxxl),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        if (firstUse) Icons.Default.PhotoLibrary else Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(Space.shutterIcon)
                    )
                    Spacer(Modifier.height(Space.lg))
                    Text(
                        if (firstUse) "还没有记录" else "没有符合条件的记录",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        if (firstUse) "拍照或从相册选图，保存后就能在这里查找"
                        else "试试更短的关键词，或清空筛选条件",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Space.xl))
                    Button(onClick = { if (firstUse) onGoCapture() else reset() }) {
                        Text(if (firstUse) "去拍照或选图" else "查看全部记录")
                    }
                }
            }
        } else {
            itemsIndexed(shown, key = { _, item -> item.record.id }) { index, item ->
                GroupedRow(index, shown.lastIndex) {
                    RecordRow(
                        item,
                        photoFile = vm::photoFile,
                        onEdit = { onEdit(item.record.id) },
                        onDelete = { pendingDelete = item }
                    )
                }
            }
        }
    }

    // 删除会连带删掉照片文件，不可恢复 —— 必须先问一次。
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条记录？") },
            text = {
                Text(
                    "「${target.record.awardName.ifBlank { "未填写获奖名称" }}」" +
                        "和它的 ${target.photos.size} 张照片会一起删除，无法恢复"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteRecord(target)
                    pendingDelete = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun RecordSearchField(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    TextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text("搜名称、单位、备注", style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (query.isEmpty()) null else {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, "清空关键词") } }
        },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "搜索记录" },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun RecordRow(
    item: RecordWithPhotos,
    photoFile: (String) -> File,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val record = item.record
    val missing = record.missingFields()

    JicunRow(onClick = onEdit) {
        PhotoThumb(item.photos.firstOrNull()?.let { photoFile(it.fileName) })
        Spacer(Modifier.width(Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                record.awardName.ifBlank { "未填写获奖名称" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Space.xxs))
            Text(
                listOfNotNull(
                    record.wuyu.ifBlank { null },
                    record.awardDate.ifBlank { "未填写时间" },
                    record.level.takeIf { it.isNotBlank() },
                    record.grade.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (missing.isNotEmpty() || item.photos.size > 1) {
                Spacer(Modifier.height(Space.xxs))
                Text(
                    buildString {
                        if (missing.isNotEmpty()) append("待补充：${missing.joinToString("、")}")
                        if (missing.isNotEmpty() && item.photos.size > 1) append("  ·  ")
                        if (item.photos.size > 1) append("${item.photos.size} 张证明")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (missing.isNotEmpty()) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(Space.touch)) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "删除记录，${record.awardName}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Space.xl)
            )
        }
    }
}
