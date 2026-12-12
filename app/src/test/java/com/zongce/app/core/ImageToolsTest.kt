// 验证缩略图采样边界和 JPEG 压缩顺序，不依赖 Android 图像解码器。
package com.zongce.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImageToolsTest {
    @Test
    fun thumbnailSamplingUsesPowersOfTwoAndRejectsInvalidTarget() {
        assertEquals(1, ImageTools.sampleSize(320, 400))
        assertEquals(1, ImageTools.sampleSize(400, 400))
        assertEquals(2, ImageTools.sampleSize(401, 400))
        assertEquals(16, ImageTools.sampleSize(4032, 400))
        assertThrows(IllegalArgumentException::class.java) {
            ImageTools.sampleSize(4032, 0)
        }
    }

    @Test
    fun identicalDecodedSizesShareOneSetOfQualityAttempts() {
        // 4032 的四档目标长边分别得到 2、4、4、4 倍采样。
        val attempts = ImageTools.jpegAttempts(4032)
        assertEquals(listOf(2, 4), attempts.keys.toList())
        assertEquals(listOf(88, 80, 70), attempts[2])
        assertEquals(listOf(88, 80, 70, 65), attempts[4])
        assertEquals(mapOf(1 to listOf(88, 80, 70, 65)), ImageTools.jpegAttempts(1000))
    }

    @Test
    fun fallbackKeepsItsOwnSampleWhenSmallerThanThePreviousAttempt() {
        val attempts = ImageTools.jpegAttempts(3000)
        assertEquals(listOf(2, 4), attempts.keys.toList())
        assertEquals(listOf(88, 80, 70), attempts[2])
        assertEquals(listOf(65), attempts[4])
    }
}
