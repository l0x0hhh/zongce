// 共享表单和列表组件，按显示尺寸加载缩略图并限制解码并发及缓存占用。
package com.zongce.app.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zongce.app.core.ImageTools
import com.zongce.app.data.WUYU_LIST
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/** 字段标签：独立成行，不用浮动标签。中文浮动标签会和输入内容抢同一条基线。 */
@Composable
fun FieldLabel(text: String, required: Boolean = false) {
    Text(
        if (required) "$text *" else text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 填充式输入框（iOS 观感）：浅灰底、无描边、10dp 圆角。
 * 聚焦时才起一条品牌色描边 —— 未聚焦时留同宽透明边框，避免聚焦瞬间布局跳动。
 */
@Composable
fun JicunTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    placeholder: String = "",
    supporting: String? = null,
    singleLine: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.small
    val stroke = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent

    Column(modifier = modifier.fillMaxWidth()) {
        FieldLabel(label, required)
        Spacer(Modifier.height(Space.sm))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            interactionSource = interaction,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = if (required) "$label，必填" else label }
                .defaultMinSize(minHeight = Space.field)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.5.dp, stroke, shape)
                .padding(horizontal = Space.lg, vertical = Space.md),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    inner()
                }
            }
        )
        if (supporting != null) {
            Spacer(Modifier.height(Space.xs))
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 选择型字段：外观与输入框完全一致（同高、同底、同圆角），只有右侧换成箭头。
 * 「看起来一样的元素行为必须一样」—— 两个字段长得不同会让用户以为它们不是一类。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    options: List<String> = emptyList(),
    groups: List<Pair<String, List<String>>> = emptyList(),
    placeholder: String = "请选择"
) {
    var expanded by remember { mutableStateOf(false) }
    val sections = if (groups.isEmpty()) listOf("" to options) else groups

    Column(modifier = modifier.fillMaxWidth()) {
        FieldLabel(label)
        Spacer(Modifier.height(Space.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Space.field)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button, onClickLabel = "选择$label") { expanded = true }
                .semantics { contentDescription = "$label，${value.ifBlank { placeholder }}" }
                .padding(horizontal = Space.lg, vertical = Space.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyLarge,
                color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Space.sm))
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (expanded) {
        ModalBottomSheet(
            onDismissRequest = { expanded = false },
            // 灰底：面板靠"灰底浮白卡"表达分组，纯白底会让每一组都失去边界。
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.page)
                    .padding(bottom = Space.xxxl)
            ) {
                Text(label, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.xs))
                Text(
                    if (value.isBlank()) "还没有选择" else "当前 $value",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                sections.forEachIndexed { index, (section, values) ->
                    Spacer(Modifier.height(Space.xxl))
                    if (section.isNotBlank()) {
                        Text(
                            section,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = Space.xs, bottom = Space.sm)
                        )
                    }
                    OptionGroup(values = values, selected = value) { picked ->
                        onChange(picked)
                        expanded = false
                    }
                    if (index == sections.lastIndex) Spacer(Modifier.height(Space.lg))
                }
            }
        }
    }
}

/** 一组选项共用一张白卡，组内用内缩分隔线切开 —— iOS 分组列表的标准做法。 */
@Composable
private fun OptionGroup(
    values: List<String>,
    selected: String,
    onPick: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            values.forEachIndexed { index, option ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = Space.lg, end = Space.lg),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                OptionRow(text = option, selected = option == selected) { onPick(option) }
            }
        }
    }
}

/**
 * 选项行：最小高度 44dp。
 * 按下反馈用整行变色而不是涟漪 —— 涟漪是圆形扩散，在整行宽度上会显得散；
 * 行高亮才和"我点的是这一行"对应得上。
 */
@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    JicunRow(
        onClick = onClick,
        modifier = Modifier.heightIn(min = Space.touch)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(Modifier.width(Space.sm))
            Icon(
                Icons.Default.Check,
                contentDescription = "已选择",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** 五育选项尽量排成一行，窄屏或大字时改成等宽的两行。 */
@Composable
fun CategoryPicker(selected: String, onSelect: (String) -> Unit, includeAll: Boolean = false) {
    val labels = remember(includeAll) { if (includeAll) listOf("全部") + WUYU_LIST else WUYU_LIST }
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val fontSize = MaterialTheme.typography.labelLarge.fontSize
        val minWidth = with(LocalDensity.current) { fontSize.toDp() * 2 } + Space.lg + Space.xxs
        val capacity = ((maxWidth + Space.sm) / (minWidth + Space.sm)).toInt()
        val columns = when {
            capacity >= labels.size -> labels.size
            capacity >= 3 -> 3
            else -> capacity.coerceAtLeast(1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            labels.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    row.forEach { label ->
                        JicunChip(label, label == selected, { onSelect(label) }, Modifier.weight(1f))
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * 胶囊选择器：学年切换、五育筛选共用同一颗组件。
 * 选中是品牌实心、未选中是浅灰 —— 不用描边，描边在浅底上会显得毛糙。
 * 36dp 高：低于 44dp 的点击目标下限，但胶囊本身左右留白充足（横向点击面远大于 44dp），
 * 密集筛选场景下这个取舍是值得的。
 */
@Composable
fun JicunChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        pressed -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(background)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = Space.sm, vertical = Space.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = foreground)
    }
}

/**
 * 可点列表行：整行高亮，不用涟漪。
 * 涟漪是圆形扩散，铺在一整行的宽度上会显得散；行高亮才对得上"我点的是这一行"。
 * 内边距放在点击区之内 —— 否则高亮只有内容区那一条，按到空白处毫无反馈。
 */
@Composable
fun JicunRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = Space.lg,
        vertical = Space.md
    ),
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (pressed) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** 一条记录就是一个惰性列表项，首尾才圆角，分隔线内缩。 */
@Composable
fun GroupedRow(index: Int, lastIndex: Int, content: @Composable () -> Unit) {
    val top = if (index == 0) Space.groupedCorner else 0.dp
    val bottom = if (index == lastIndex) Space.groupedCorner else 0.dp
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(top, top, bottom, bottom)
    ) {
        Column {
            content()
            if (index < lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = Space.lg),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

// 缓存只持有私有目录的小图，不保留相册 URI 或原图，淘汰时交给仍在绘制的页面释放。
private val thumbnails = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}
private val decodeSlots = Semaphore(2)

@Composable
fun PhotoThumb(file: File?, size: Dp = Space.thumbnail) {
    PreviewImage(file, size) { edge ->
        if (file == null || !file.isFile) return@PreviewImage null
        val key = "${file.path}:${file.lastModified()}:${file.length()}:$edge"
        thumbnails.get(key) ?: ImageTools.thumbnail(file, edge)?.also { thumbnails.put(key, it) }
    }
}

@Composable
fun UriPhotoThumb(uri: Uri) {
    val context = LocalContext.current
    PreviewImage(uri, Space.preview) { edge -> ImageTools.thumbnail(context, uri, edge) }
}

@Composable
private fun PreviewImage(source: Any?, size: Dp, load: (Int) -> Bitmap?) {
    val edge = with(LocalDensity.current) { (size.toPx() * 1.5f).toInt().coerceIn(96, 400) }
    // 换图时一起丢弃上一张的展示状态，避免慢磁盘下短暂显示其他记录的照片。
    key(source, edge) {
        val bitmap by produceState<Bitmap?>(null) {
            if (source != null) {
                value = decodeSlots.withPermit {
                    withContext(Dispatchers.IO) { runCatching { load(edge) }.getOrNull() }
                }
            }
        }
        val image = bitmap
        val modifier = Modifier.size(size).clip(MaterialTheme.shapes.small)
        if (image == null) {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Space.xxl)
                )
            }
        } else {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
    }
}
