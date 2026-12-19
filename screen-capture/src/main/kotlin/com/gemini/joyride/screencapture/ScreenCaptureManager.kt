package com.gemini.joyride.screencapture

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.view.Surface
import com.gemini.joyride.core.SafeLog
import com.gemini.joyride.core.ScreenFrame
import java.nio.ByteOrder

/**
 * Owns one MediaProjection session. The consent Intent is obtained by the Activity;
 * a fresh token is required for every session (Android 14+ forbids reuse).
 */
class ScreenCaptureManager {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var surface: Surface? = null
    private val sampler = FrameSampler()
    private var width: Int = 0
    private var height: Int = 0
    private var density: Int = 1

    var onStopped: (() -> Unit)? = null

    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            SafeLog.w("ScreenCapture", "Projection stopped by system or user")
            onStopped?.invoke()
            release()
        }

        override fun onCapturedContentResize(newWidth: Int, newHeight: Int) {
            if (newWidth > 0 && newHeight > 0) resize(newWidth, newHeight)
        }
    }

    @SuppressLint("WrongConstant")
    fun start(token: MediaProjection, w: Int, h: Int, dpi: Int) {
        release()
        projection = token
        width = w; height = h; density = dpi
        imageReader = ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 2)
        surface = imageReader?.surface
        virtualDisplay = token.createVirtualDisplay(
            "GeminiJoyrideCapture", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface, null, null,
        )
        token.registerCallback(callback, null)
        sampler.reset()
    }

    fun resize(w: Int, h: Int) {
        if (w == width && h == height) return
        width = w; height = h
        imageReader?.close()
        imageReader = ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 2)
        surface = imageReader?.surface
        virtualDisplay?.resize(w, h, density)
        virtualDisplay?.setSurface(surface)
        sampler.reset()
    }

    /** Returns null when there is no new frame or the frame is a duplicate. */
    fun latestFrame(): ScreenFrame? {
        val reader = imageReader ?: return null
        val image: Image = reader.acquireLatestImage() ?: return null
        return try {
            val bitmap = image.toBitmap(width, height)
            sampler.sample(bitmap)
        } finally {
            image.close()
        }
    }

    fun release() {
        runCatching { projection?.unregisterCallback(callback) }
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { surface?.release() }
        projection = null; virtualDisplay = null; imageReader = null; surface = null
    }

    private fun Image.toBitmap(w: Int, h: Int): Bitmap {
        val plane = planes[0]
        val buffer = plane.buffer.apply { rewind() }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        if (rowStride == w * pixelStride && pixelStride == 4) {
            val pixels = IntArray(w * h)
            buffer.order(ByteOrder.nativeOrder()).asIntBuffer().get(pixels)
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        } else {
            val row = ByteArray(w * 4)
            val pixels = IntArray(w)
            for (y in 0 until h) {
                buffer.position(y * rowStride)
                buffer.get(row)
                for (x in 0 until w) {
                    val i = x * pixelStride
                    pixels[x] = (row[i + 3].toInt() and 0xff shl 24) or
                        (row[i].toInt() and 0xff shl 16) or
                        (row[i + 1].toInt() and 0xff shl 8) or
                        (row[i + 2].toInt() and 0xff)
                }
                bitmap.setPixels(pixels, 0, w, 0, y, w, 1)
            }
        }
        return bitmap
    }
}

/** Same-process handoff of the consent token from Activity to the foreground service. */
object ProjectionHolder {
    @Volatile var current: MediaProjection? = null
}
