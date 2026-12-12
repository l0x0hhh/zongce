// 缩略图与导出共用采样和旋转规则，同一采样尺寸只解码一次。
package com.zongce.app.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

object ImageTools {
    private const val TARGET_BYTES = 3_500_000
    private val EDGES = intArrayOf(2400, 2000, 1600)
    private val QUALITIES = listOf(88, 80, 70)

    /** 只直传尺寸合规的 JPEG，避免把 MIME 缺失时默认的 .jpg 后缀当成真实格式。 */
    fun toJpeg(file: File): ByteArray {
        val bounds = readBounds { BitmapFactory.decodeFile(file.path, it) }
            ?: error("无法解码照片")
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (bounds.outMimeType == "image/jpeg" && longEdge <= EDGES.first() &&
            file.length() <= TARGET_BYTES
        ) {
            return file.readBytes()
        }

        val rotation = readRotation { file.inputStream() }
        val output = ByteArrayOutputStream()
        for ((sample, qualities) in jpegAttempts(longEdge)) {
            val bitmap = BitmapFactory.decodeFile(file.path, options(sample)) ?: continue
            val rotated = rotate(bitmap, rotation)
            try {
                for (quality in qualities) {
                    // 未达标时复用缓冲区，只有最终结果需要复制为 ByteArray。
                    output.reset()
                    check(rotated.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        "无法压缩照片"
                    }
                    if (output.size() <= TARGET_BYTES) return output.toByteArray()
                }
            } finally {
                rotated.recycle()
            }
        }
        error("无法将照片转换为符合大小要求的 JPG")
    }

    /** 目标长边不同也可能落在同一采样倍数，末档仍按 1280 像素、质量 65 尝试。 */
    internal fun jpegAttempts(longEdge: Int): Map<Int, List<Int>> = buildMap {
        for (edge in EDGES) put(sampleSize(longEdge, edge), QUALITIES)
        val last = sampleSize(longEdge, 1280)
        put(last, get(last).orEmpty() + 65)
    }

    fun thumbnail(file: File, edge: Int = 400): Bitmap? = thumbnail(
        edge,
        decode = { BitmapFactory.decodeFile(file.path, it) },
        open = { file.inputStream() }
    )

    fun thumbnail(context: Context, uri: Uri, edge: Int = 400): Bitmap? {
        val resolver = context.contentResolver
        return thumbnail(
            edge,
            decode = { opts ->
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            },
            open = { resolver.openInputStream(uri) }
        )
    }

    private inline fun thumbnail(
        edge: Int,
        decode: (BitmapFactory.Options) -> Bitmap?,
        open: () -> InputStream?
    ): Bitmap? {
        val bounds = readBounds(decode) ?: return null
        val sample = sampleSize(maxOf(bounds.outWidth, bounds.outHeight), edge)
        val bitmap = decode(options(sample)) ?: return null
        return rotate(bitmap, readRotation(open))
    }

    private inline fun readBounds(decode: (BitmapFactory.Options) -> Bitmap?): BitmapFactory.Options? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        return bounds.takeIf { it.outWidth > 0 && it.outHeight > 0 }
    }

    internal fun sampleSize(longEdge: Int, targetEdge: Int): Int {
        require(targetEdge > 0) { "目标尺寸必须大于零" }
        var sample = 1
        while (longEdge / sample > targetEdge) sample *= 2
        return sample
    }

    private fun options(sample: Int) = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }

    private inline fun readRotation(open: () -> InputStream?): Int = try {
        open()?.use { ExifInterface(it).rotationDegrees } ?: 0
    } catch (_: Exception) {
        0
    }

    private fun rotate(src: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return src
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        return rotated
    }
}
