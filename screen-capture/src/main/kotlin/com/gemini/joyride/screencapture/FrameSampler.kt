package com.gemini.joyride.screencapture

import android.graphics.Bitmap
import com.gemini.joyride.core.ScreenFrame
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

/** Compresses and deduplicates frames to keep free-tier quota usage low. */
class FrameSampler(
    private val maxEdge: Int = 1080,
    private val quality: Int = 70,
) {
    private var lastDigest: String? = null

    fun sample(source: Bitmap): ScreenFrame? {
        val scale = minOf(1f, maxEdge.toFloat() / maxOf(source.width, source.height))
        val width = maxOf(1, (source.width * scale).toInt())
        val height = maxOf(1, (source.height * scale).toInt())
        val bitmap = if (scale == 1f) source else Bitmap.createScaledBitmap(source, width, height, true)
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        val jpeg = stream.toByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(jpeg).joinToString("") { "%02x".format(it) }
        if (digest == lastDigest) return null
        lastDigest = digest
        return ScreenFrame(width, height, jpeg, digest, System.currentTimeMillis())
    }

    fun reset() { lastDigest = null }
}
