// 说明拍照与相册的自动填写流程，保留系统相机和多图选择入口。
package com.zongce.app.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.FileProvider
import com.zongce.app.R
import com.zongce.app.WidgetActions
import java.io.File

@Composable
fun CaptureScreen(
    vm: RecordViewModel,
    recordCount: Int,
    widgetAction: String?,
    onWidgetActionConsumed: () -> Unit,
    onGoEntry: () -> Unit,
    onGoAchievement: () -> Unit,
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    var tmpUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = tmpUri
        tmpUri = null
        if (ok && uri != null) {
            vm.setPendingUris(listOf(uri))
            onGoEntry()
        }
    }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            vm.setPendingUris(uris.distinct())
            onGoEntry()
        }
    }

    fun openCamera() {
        try {
            val uri = createCameraUri(context)
            tmpUri = uri
            takePicture.launch(uri)
        } catch (_: Exception) {
            tmpUri = null
            Toast.makeText(context, "暂时无法打开相机，请从相册选择照片", Toast.LENGTH_LONG).show()
        }
    }

    fun openAlbum() {
        try {
            pickPhotos.launch("image/*")
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(context, "没有可用的图片选择器，请尝试拍照", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(widgetAction) {
        when (widgetAction) {
            WidgetActions.CAPTURE -> openCamera()
            WidgetActions.PICK_PHOTOS -> openAlbum()
            else -> return@LaunchedEffect
        }
        onWidgetActionConsumed()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < Space.compactHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = Space.page, vertical = Space.lg),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.widget_logo),
                    contentDescription = null,
                    modifier = Modifier.size(Space.touch)
                )
                Spacer(Modifier.width(Space.sm))
                Text(
                    "暨存",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                TextButton(onClick = onCheckUpdate) {
                    Icon(Icons.Default.SystemUpdate, null, Modifier.size(Space.xl))
                    Spacer(Modifier.width(Space.xs))
                    Text("检查更新", style = MaterialTheme.typography.labelMedium)
                }
            }

            Column(
                modifier = Modifier.padding(vertical = if (compact) Space.md else Space.xxxl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShutterButton(compact = compact, onClick = ::openCamera)
                Spacer(Modifier.height(if (compact) Space.md else Space.xxl))
                Text("拍下证书", style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(Space.sm))
                Text(
                    "自动填写获奖信息，核对后保存",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                    JicunRow(onClick = ::openAlbum) {
                        Box(
                            modifier = Modifier.size(Space.touch)
                                .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PhotoLibrary, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(Space.md))
                        Column(Modifier.weight(1f)) {
                            Text("从相册选择", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(Space.xxs))
                            Text(
                                "多张合为一条，先识别第一张",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(Space.md))
                if (recordCount > 0) {
                    TextButton(onClick = onGoAchievement) {
                        Text("已存 $recordCount 条 · 查看成果")
                        Icon(Icons.Default.ChevronRight, null, Modifier.size(Space.xl))
                    }
                } else {
                    Box(Modifier.heightIn(min = Space.touch), contentAlignment = Alignment.Center) {
                        Text(
                            "照片与记录仅保存在这台设备上",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShutterButton(compact: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = Motion.DAMPING, stiffness = Motion.STIFFNESS),
        label = "shutterScale"
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(Space.md)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .padding(Space.xs)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .size(if (compact) Space.compactShutter else Space.shutter),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.PhotoCamera,
            contentDescription = "拍照",
            modifier = Modifier.size(Space.shutterIcon),
            tint = MaterialTheme.colorScheme.onPrimary
        )
    }
}

private fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera_tmp").apply { mkdirs() }
    val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
