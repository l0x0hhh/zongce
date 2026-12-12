// 中文模型随包提供，一次仅解码一张照片，识别原文不写入磁盘或日志。
package com.zongce.app.core

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object CertificateRecognizer {
    private const val MAX_EDGE = 2400
    private val reading = Mutex()

    suspend fun read(context: Context, uri: Uri): CertificateFields = withContext(Dispatchers.IO) {
        reading.withLock {
            val bitmap = ImageTools.thumbnail(context, uri, MAX_EDGE) ?: error("照片无法读取")
            try {
                ensureActive()
                val options = ChineseTextRecognizerOptions.Builder().build()
                TextRecognition.getClient(options).use { recognizer ->
                    // 等模型用完再回收位图，切换照片或离开页面后不再解析旧结果。
                    val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
                    ensureActive()
                    CertificateParser.parse(result.text)
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
