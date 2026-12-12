// 新增记录自动读取首张照片，换图可重新识别，手填内容和已有记录始终优先。
package com.zongce.app.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zongce.app.core.AcademicYear
import com.zongce.app.core.CertificateDraft
import com.zongce.app.core.CertificateFields
import com.zongce.app.core.CertificateRecognizer
import com.zongce.app.core.EntryField
import com.zongce.app.data.RecordWithPhotos
import com.zongce.app.data.AwardRecord
import com.zongce.app.data.LEVEL_OPTIONS
import com.zongce.app.data.ROLE_GROUPS
import kotlinx.coroutines.CancellationException
import java.util.UUID

@Composable
fun EntryScreen(
    vm: RecordViewModel,
    recordId: Long,
    onDone: () -> Unit
) {
    var loaded by remember(recordId) { mutableStateOf(recordId == 0L) }
    var original by remember(recordId) { mutableStateOf<RecordWithPhotos?>(null) }
    LaunchedEffect(recordId) {
        if (recordId != 0L) {
            original = vm.loadRecord(recordId)
            loaded = true
        }
    }
    when {
        !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        recordId != 0L && original == null -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("找不到这条记录") },
            text = { Text("记录可能已删除，请返回后重新选择") },
            confirmButton = { TextButton(onClick = onDone) { Text("返回") } }
        )
        else -> EntryForm(vm, original, onDone)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryForm(vm: RecordViewModel, original: RecordWithPhotos?, onDone: () -> Unit) {
    val context = LocalContext.current
    val session = rememberSaveable { UUID.randomUUID().toString() }
    val saveState by vm.saveState.collectAsState()
    val saving = saveState?.saving == true
    val record = original?.record
    val startDate = rememberSaveable { record?.awardDate ?: AcademicYear.today() }
    var draft by rememberSaveable { mutableStateOf(CertificateDraft.from(record)) }
    val wuyu = draft[EntryField.CATEGORY]
    val awardName = draft[EntryField.NAME]
    val awardDate = draft[EntryField.DATE].ifEmpty { startDate }
    val level = draft[EntryField.LEVEL]
    val grade = draft[EntryField.GRADE]
    val issuer = draft[EntryField.ISSUER]
    val role = draft[EntryField.ROLE]
    var note by rememberSaveable { mutableStateOf(record?.note.orEmpty()) }
    var removedIds by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    var extraUris by rememberSaveable {
        mutableStateOf<List<Uri>>(if (record == null) vm.pendingUris.value.distinct() else emptyList())
    }
    val existingPhotos = remember(original, removedIds) {
        original?.photos.orEmpty().filterNot { it.id in removedIds }
    }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var blockedMsg by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val yearCheck = remember(awardDate) { AcademicYear.check(awardDate) }
    val photos = remember(existingPhotos, extraUris) {
        existingPhotos.map { Uri.fromFile(vm.photoFile(it.fileName)) } + extraUris
    }
    val photoTotal = photos.size
    var source by rememberSaveable { mutableStateOf(extraUris.firstOrNull()) }
    var scan by rememberSaveable {
        mutableStateOf(if (source == null) ScanState.READY else ScanState.READING)
    }

    fun read(uri: Uri?) {
        draft = draft.undo()
        source = uri
        scan = if (uri == null) ScanState.READY else ScanState.READING
    }

    if (scan == ScanState.READING && !saving) {
        LaunchedEffect(source) {
            val requested = source ?: return@LaunchedEffect
            val fields = try {
                CertificateRecognizer.read(context.applicationContext, requested)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                // 部分设备无法装载模型的原生库，仍可继续手动录入。
                null
            }
            if (source != requested || scan != ScanState.READING || saveState?.saving == true) {
                return@LaunchedEffect
            }
            if (fields != null) draft = draft.suggest(fields)
            scan = when (fields) {
                null -> ScanState.FAILED
                CertificateFields() -> ScanState.EMPTY
                else -> ScanState.FINISHED
            }
        }
    }

    fun leave() {
        if (record == null) vm.clearPending()
        onDone()
    }

    fun goBack() {
        if (saving) return
        val dirty = extraUris.isNotEmpty() || removedIds.isNotEmpty() ||
            wuyu != record?.wuyu.orEmpty() || awardName != record?.awardName.orEmpty() ||
            awardDate != startDate || level != record?.level.orEmpty() ||
            grade != record?.grade.orEmpty() || role != record?.role.orEmpty() ||
            issuer != record?.issuer.orEmpty() || note != record?.note.orEmpty()
        if (dirty) confirmDiscard = true else leave()
    }
    BackHandler { goBack() }

    LaunchedEffect(saveState) {
        val result = saveState ?: return@LaunchedEffect
        if (result.session != session || result.saving) return@LaunchedEffect
        vm.consumeSave(session)
        if (result.error != null) {
            blockedMsg = result.error
        } else {
            Toast.makeText(context, "已保存到 ${yearCheck.academicYear} 学年", Toast.LENGTH_SHORT).show()
            leave()
        }
    }

    val addPhotos = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val next = (extraUris + uris).distinct()
        if (next.size < extraUris.size + uris.size) {
            Toast.makeText(context, "已跳过重复选择的照片", Toast.LENGTH_SHORT).show()
        }
        if (extraUris.isEmpty() && next.isNotEmpty() && source == null) read(next.first())
        extraUris = next
    }

    fun save() {
        when {
            wuyu.isBlank() -> blockedMsg = "请选择五育分类，导出时会按分类整理照片"
            awardName.isBlank() -> blockedMsg = "请填写证书上的获奖名称"
            yearCheck.status == AcademicYear.Status.OUT_OF_RANGE -> blockedMsg = yearCheck.message
            else -> vm.saveRecord(
                session = session,
                record = AwardRecord(
                    id = record?.id ?: 0L,
                    wuyu = wuyu,
                    awardName = awardName.trim(),
                    awardDate = awardDate,
                    level = level,
                    grade = grade.trim(),
                    role = role,
                    issuer = issuer.trim(),
                    note = note.trim()
                ),
                newUris = extraUris,
                removedIds = removedIds
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = ::goBack, enabled = !saving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                if (record == null) "新增记录" else "编辑记录",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Button(onClick = ::save, enabled = !saving, modifier = Modifier.heightIn(min = Space.touch)) {
                Text("保存")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.page, vertical = Space.lg)
        ) {
            // ---------- 证明材料 ----------
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("证明材料")
                Spacer(Modifier.width(Space.sm))
                Text(
                    if (photoTotal > 1) "$photoTotal 张 · 点图识别" else "$photoTotal 张",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        try {
                            addPhotos.launch("image/*")
                        } catch (_: android.content.ActivityNotFoundException) {
                            blockedMsg = "没有可用的图片选择器，暂时无法添加照片"
                        }
                    },
                    modifier = Modifier.heightIn(min = Space.touch)
                ) { Text("添加照片") }
            }
            Spacer(Modifier.height(Space.sm))
            if (photoTotal == 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "可以先保存文字，导出前需补齐照片",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Space.lg)
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    itemsIndexed(existingPhotos, key = { _, photo -> photo.id }) { index, photo ->
                        PhotoPreview(
                            label = if (source == photos[index] && photoTotal > 1) "当前照片" else "已保存",
                            onRead = { read(photos[index]) },
                            number = index + 1,
                            onRemove = {
                                if (source == photos[index]) read(null)
                                removedIds = removedIds + photo.id
                            }
                        ) {
                            PhotoThumb(file = vm.photoFile(photo.fileName), size = Space.preview)
                        }
                    }
                    itemsIndexed(extraUris, key = { _, uri -> uri.toString() }) { index, uri ->
                        PhotoPreview(
                            label = if (source == uri && photoTotal > 1) "当前照片" else "待保存",
                            onRead = { read(uri) },
                            number = existingPhotos.size + index + 1,
                            onRemove = {
                                if (source == uri) read(null)
                                extraUris = extraUris - uri
                            }
                        ) {
                            UriPhotoThumb(uri = uri)
                        }
                    }
                }
                Spacer(Modifier.height(Space.md))
                CertificateAutofill(
                    state = scan,
                    suggestions = draft.suggestions.keys,
                    multiple = photoTotal > 1,
                    onRead = { read(source ?: photos.first()) },
                    onUndo = { read(null) }
                )
            }

            Spacer(Modifier.height(Space.xl))

            // ---------- 归到五育（必选） ----------
            FieldLabel("五育分类", required = true)
            Spacer(Modifier.height(Space.sm))
            CategoryPicker(selected = wuyu, onSelect = { draft = draft.edit(EntryField.CATEGORY, it) })

            Spacer(Modifier.height(Space.lg))

            // ---------- 获奖名称（必填） ----------
            JicunTextField(
                value = awardName,
                onValueChange = { draft = draft.edit(EntryField.NAME, it) },
                label = "获奖名称",
                required = true,
                placeholder = "填写证书上的完整名称"
            )

            Spacer(Modifier.height(Space.lg))

            // ---------- 获奖时间（必填 + 自动归属学年） ----------
            FieldLabel("获奖时间", required = true)
            Spacer(Modifier.height(Space.sm))
            DateField(value = awardDate, onClick = { showPicker = true })
            Spacer(Modifier.height(Space.sm))
            YearHint(yearCheck)
            Spacer(Modifier.height(Space.xs))
            Text(
                if (record == null && draft[EntryField.DATE].isEmpty()) {
                    "暂用今天，请核对证书上的日期"
                } else "请核对证书上的获奖日期",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(Space.lg))

            Text("补充信息", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Space.xs))
            Text(
                "级别、等级和角色可稍后填写，导出前会提醒",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(Space.lg))
            DropdownField(
                label = "获奖级别",
                value = level,
                options = LEVEL_OPTIONS,
                onChange = { draft = draft.edit(EntryField.LEVEL, it) }
            )

            Spacer(Modifier.height(Space.lg))

            JicunTextField(
                value = grade,
                onValueChange = { draft = draft.edit(EntryField.GRADE, it) },
                label = "获奖等级或名次",
                supporting = "按证书原文填写，如一等奖、金奖、第2名"
            )

            Spacer(Modifier.height(Space.lg))

            DropdownField(
                label = "本人角色或排名",
                value = role,
                onChange = { draft = draft.edit(EntryField.ROLE, it) },
                groups = ROLE_GROUPS
            )

            Spacer(Modifier.height(Space.lg))

            JicunTextField(
                value = issuer,
                onValueChange = { draft = draft.edit(EntryField.ISSUER, it) },
                label = "发证或主办单位"
            )

            Spacer(Modifier.height(Space.lg))

            JicunTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注（不随材料导出）",
                singleLine = false
            )

            Spacer(Modifier.height(Space.xxxl))
        }
    }

    if (saving) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(shape = MaterialTheme.shapes.large) {
                Row(Modifier.padding(Space.xxl), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(Space.xxl))
                    Spacer(Modifier.width(Space.lg))
                    Text("正在保存")
                }
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃这次编辑？") },
            text = { Text("这次填写的内容和照片改动将不会保存") },
            confirmButton = {
                TextButton(onClick = ::leave) { Text("放弃编辑", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("继续编辑") }
            }
        )
    }

    if (showPicker) {
        val initMillis = remember(awardDate) {
            runCatching { AcademicYear.pickerMillis(awardDate) }.getOrNull()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        draft = draft.edit(EntryField.DATE, AcademicYear.pickerDate(it))
                    }
                    showPicker = false
                }) { Text("确定") }
            }
        ) { DatePicker(state = state) }
    }

    blockedMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { blockedMsg = null },
            confirmButton = { TextButton(onClick = { blockedMsg = null }) { Text("知道了") } },
            title = { Text("请检查记录") },
            text = { Text(msg) }
        )
    }
}

/** 日期字段：外观与输入框、选择框完全一致，只是右侧换成日历图标。 */
@Composable
private fun DateField(value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Space.field)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClickLabel = "选择获奖时间", onClick = onClick)
            .semantics { contentDescription = "获奖时间，必填" }
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            value.ifBlank { "请选择" },
            style = MaterialTheme.typography.bodyLarge,
            color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(Space.sm))
        Icon(
            Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Space.xl)
        )
    }
}

/**
 * 学年归属提示。
 * 三个状态直接把 check.message 原样输出 —— message 自身已经说清了是哪一种边界情况，
 * 外面再套一层前缀会变成"边界日：边界日（2026-09-01）：…"这种重复。
 */
@Composable
private fun YearHint(check: AcademicYear.Check) {
    val color = when (check.status) {
        AcademicYear.Status.OK -> MaterialTheme.colorScheme.onSurfaceVariant
        AcademicYear.Status.BOUNDARY -> MaterialTheme.colorScheme.tertiary
        AcademicYear.Status.OUT_OF_RANGE -> MaterialTheme.colorScheme.error
    }
    Text(check.message, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun PhotoPreview(
    label: String,
    number: Int,
    onRead: () -> Unit,
    onRemove: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.size(Space.preview).clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = "识别第 ${number} 张照片", onClick = onRead)
    ) {
        content()
        IconButton(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).size(Space.touch)
        ) {
            Box(
                modifier = Modifier.size(Space.photoBadge)
                    .background(Color.Black.copy(alpha = 0.64f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "移除第 ${number} 张照片",
                    tint = Color.White,
                    modifier = Modifier.size(Space.lg)
                )
            }
        }
        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Text(
                label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xxs)
            )
        }
    }
}
