// 照片导入与恢复只复用内容相同的原图，回滚时区分新增文件和共用文件。
package com.zongce.app.data

import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.DigestOutputStream
import java.security.MessageDigest

internal object PhotoImport {
    private const val BUFFER_SIZE = 64 * 1024

    fun store(
        dir: File,
        extension: String,
        onCreated: (String) -> Unit = {},
        open: () -> InputStream?
    ): File {
        val staged = File.createTempFile("import-", ".part", dir)
        try {
            // MD5 仅用于兼容原有文件名，不用于判定照片相同。
            val digest = MessageDigest.getInstance("MD5")
            val size = open()?.use { source ->
                DigestOutputStream(staged.outputStream(), digest).use { target ->
                    source.copyTo(target, BUFFER_SIZE)
                }
            } ?: error("无法读取照片")
            check(size > 0) { "照片文件为空" }
            val prefix = digest.digest().take(4).joinToString("") { "%02x".format(it) }
            return commit(staged, prefix, extension, onCreated)
        } finally {
            staged.delete()
        }
    }

    // 只串行化重名检查和提交，多个来源的读取和哈希计算可以并行。
    @Synchronized
    private fun commit(staged: File, prefix: String, extension: String, onCreated: (String) -> Unit): File {
        var index = 1
        while (true) {
            val suffix = if (index == 1) "" else "_$index"
            val target = File(staged.parentFile, "$prefix$suffix$extension")
            if (!target.exists()) {
                Files.move(staged.toPath(), target.toPath())
                onCreated(target.name)
                return target
            }
            if (target.isFile && sameContent(staged, target)) return target
            index++
        }
    }

    private fun sameContent(first: File, second: File): Boolean {
        var remaining = first.length()
        if (remaining != second.length()) return false
        val a = ByteArray(BUFFER_SIZE)
        val b = ByteArray(BUFFER_SIZE)
        DataInputStream(first.inputStream()).use { left ->
            DataInputStream(second.inputStream()).use { right ->
                while (remaining > 0) {
                    val count = minOf(remaining, BUFFER_SIZE.toLong()).toInt()
                    left.readFully(a, 0, count)
                    right.readFully(b, 0, count)
                    // 最后一块未覆盖的尾部来自上一次完全相等的块。
                    if (!a.contentEquals(b)) return false
                    remaining -= count
                }
            }
        }
        return true
    }
}
