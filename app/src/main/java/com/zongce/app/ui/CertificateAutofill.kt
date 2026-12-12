// 识别进度和操作留在照片旁，不抢键盘焦点，也不阻塞用户手填或保存。
package com.zongce.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.zongce.app.core.EntryField

internal enum class ScanState { READY, READING, FINISHED, EMPTY, FAILED }

@Composable
internal fun CertificateAutofill(
    state: ScanState,
    suggestions: Set<EntryField>,
    multiple: Boolean,
    onRead: () -> Unit,
    onUndo: () -> Unit
) {
    val reading = state == ScanState.READING
    val canUndo = suggestions.isNotEmpty() || reading
    val title = when (state) {
        ScanState.READY -> "识别证书，补全空白项"
        ScanState.READING -> "正在本机识别，可继续填写"
        ScanState.EMPTY -> "没读到获奖信息，可手动填写"
        ScanState.FAILED -> "暂时无法识别，可手动填写"
        ScanState.FINISHED -> if (suggestions.isEmpty()) "已保留你的填写"
            else "已填 ${suggestions.size} 项，请核对"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            Modifier.padding(start = Space.md, end = Space.xs, top = Space.xs, bottom = Space.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (reading) {
                CircularProgressIndicator(Modifier.size(Space.xl), strokeWidth = Space.xxs)
            } else {
                Icon(Icons.Default.DocumentScanner, null, Modifier.size(Space.xl), MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                val details = when {
                    suggestions.isNotEmpty() -> suggestions.joinToString("、") { it.label }
                    multiple -> "点照片可切换识别"
                    else -> null
                }
                if (details != null) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(
                onClick = if (canUndo) onUndo else onRead,
                modifier = Modifier.heightIn(min = Space.touch)
            ) {
                Text(when {
                    reading -> "取消"
                    canUndo -> "撤销"
                    state == ScanState.READY -> "识别"
                    else -> "重试"
                })
            }
        }
    }
}
