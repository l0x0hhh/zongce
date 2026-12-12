// 验证照片大流分块处理、旧命名兼容、同名前缀冲突和导入失败清理。
package com.zongce.app.data

import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PhotoImportTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun reusesExistingPhotoOnlyWhenBytesMatch() {
        val existing = folder.newFile("90015098.jpg").apply { writeText("abc") }
        val stored = PhotoImport.store(folder.root, ".jpg") { "abc".byteInputStream() }
        assertEquals(existing, stored)
        assertEquals(listOf(existing), folder.root.listFiles()!!.toList())
    }

    @Test
    fun differentPhotosWithIdenticalMd5PrefixAndLengthAreBothPreserved() {
        // 这两段等长内容的 MD5 前 8 位都为 2d900898。
        fun save(text: String) = PhotoImport.store(folder.root, ".png") { text.byteInputStream() }
        val first = save("shot-021340")
        val second = save("shot-051407")
        assertEquals("2d900898.png", first.name)
        assertEquals("2d900898_2.png", second.name)
        assertEquals(second, save("shot-051407"))
        assertEquals("shot-021340", first.readText())
        assertEquals("shot-051407", second.readText())
        assertEquals(2, folder.root.listFiles()!!.size)
    }

    @Test
    fun readsLargePhotoInBoundedChunksAndClosesIt() {
        val size = 12 * 1024 * 1024 + 17
        val source = object : InputStream() {
            var remaining = size
            var closed = false
            override fun read(): Int = error("应批量读取")
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                assertTrue(buffer.size <= 64 * 1024)
                if (remaining == 0) return -1
                val count = minOf(remaining, length)
                buffer.fill(7, offset, offset + count)
                remaining -= count
                return count
            }
            override fun close() { closed = true }
        }
        val stored = PhotoImport.store(folder.root, ".heic") { source }
        assertEquals(size.toLong(), stored.length())
        assertTrue(source.closed)
        assertEquals(stored, PhotoImport.store(folder.root, ".heic") { stored.inputStream() })
    }

    @Test
    fun interruptedMissingAndEmptySourcesLeaveNoPartialFiles() {
        val original = folder.newFile("90015098.jpg").apply { writeText("abc") }
        val interrupted = object : InputStream() {
            var started = false
            override fun read(): Int {
                if (started) throw IOException("读取中断")
                started = true
                return 1
            }
        }
        assertThrows(IOException::class.java) {
            PhotoImport.store(folder.root, ".jpg") { interrupted }
        }
        assertThrows(IllegalStateException::class.java) {
            PhotoImport.store(folder.root, ".jpg") { null }
        }
        assertThrows(IllegalStateException::class.java) {
            PhotoImport.store(folder.root, ".jpg") { "".byteInputStream() }
        }
        assertEquals(listOf(original), folder.root.listFiles()!!.toList())
        assertEquals("abc", original.readText())
    }
}
