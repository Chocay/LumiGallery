package com.alpher.lumigallery.media

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedImageTest {

    private fun webpHeader(chunk: String, flags: Int = 0): ByteArray {
        val out = ByteArray(24)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(out, 0)
        "WEBP".toByteArray(Charsets.US_ASCII).copyInto(out, 8)
        chunk.toByteArray(Charsets.US_ASCII).copyInto(out, 12)
        out[20] = flags.toByte()
        return out
    }

    @Test
    fun pathExtensionChecksAreCaseInsensitive() {
        assertTrue(AnimatedImage.isGifPath("/DCIM/cat.gif"))
        assertTrue(AnimatedImage.isGifPath("/DCIM/CAT.GIF"))
        assertFalse(AnimatedImage.isGifPath("/DCIM/photo.jpg"))
        assertFalse(AnimatedImage.isGifPath("/DCIM/gif"))

        assertTrue(AnimatedImage.mayBeAnimatedPath("/DCIM/a.gif"))
        assertTrue(AnimatedImage.mayBeAnimatedPath("/DCIM/b.WEBP"))
        assertFalse(AnimatedImage.mayBeAnimatedPath("/DCIM/c.png"))
        assertFalse(AnimatedImage.mayBeAnimatedPath("/DCIM/d.heic"))
    }

    @Test
    fun animatedWebpHeaderDetectsVp8xAnimationBit() {
        assertTrue(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8X", flags = 0x02)))
        assertTrue(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8X", flags = 0x12))) // alpha + anim
        assertFalse(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8X", flags = 0x10))) // alpha only
        assertFalse(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8X", flags = 0x00)))
        assertFalse(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8 ", flags = 0x02)))
        assertFalse(AnimatedImage.isAnimatedWebpHeader(webpHeader("VP8L", flags = 0x02)))
        assertFalse(AnimatedImage.isAnimatedWebpHeader(ByteArray(10)))
    }

    @Test
    fun fileInspectionDistinguishesGifAnimatedWebpAndStaticWebp() {
        val dir = Files.createTempDirectory("ptf-anim").toFile().apply { deleteOnExit() }
        val gif = File(dir, "loop.GIF").apply { writeBytes("GIF89a".toByteArray()); deleteOnExit() }
        val animWebp = File(dir, "sticker.webp").apply { writeBytes(webpHeader("VP8X", 0x02)); deleteOnExit() }
        val staticWebp = File(dir, "still.webp").apply { writeBytes(webpHeader("VP8X", 0x10)); deleteOnExit() }
        val jpg = File(dir, "photo.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte())); deleteOnExit() }

        assertTrue(AnimatedImage.isAnimatedImage(gif))
        assertTrue(AnimatedImage.isAnimatedImage(animWebp))
        assertFalse(AnimatedImage.isAnimatedImage(staticWebp))
        assertFalse(AnimatedImage.isAnimatedImage(jpg))
        assertFalse(AnimatedImage.isAnimatedImage(File(dir, "missing.gif")))
    }
}
