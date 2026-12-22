package com.example.detect_demo.data.source

import android.media.Image
import com.example.detect_demo.data.model.PalmGrayImage
import com.example.detect_demo.data.model.YuvFrame

object PalmGrayConverter {
    fun compactY(image: Image): PalmGrayImage? {
        if (image.format != android.graphics.ImageFormat.YUV_420_888) return null
        val crop = image.cropRect
        val plane = image.planes.firstOrNull() ?: return null
        val width = crop.width()
        val height = crop.height()
        if (width <= 0 || height <= 0) return null
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val source = plane.buffer.duplicate()
        val out = ByteArray(width * height)
        val row = ByteArray((width - 1) * pixelStride + 1)
        val base = source.position()
        for (r in 0 until height) {
            val offset = base + (crop.top + r) * rowStride + crop.left * pixelStride
            if (offset < 0 || offset + row.size > source.limit()) return null
            source.position(offset)
            source.get(row, 0, row.size)
            val dest = r * width
            for (c in 0 until width) {
                out[dest + c] = row[c * pixelStride]
            }
        }
        return PalmGrayImage(out, width, height)
    }

    fun fromYuv(frame: YuvFrame): PalmGrayImage? {
        val size = frame.width * frame.height
        if (frame.width <= 0 || frame.height <= 0 || frame.data.size < size) return null
        return PalmGrayImage(frame.data.copyOf(size), frame.width, frame.height)
    }

    fun orient(image: PalmGrayImage, degrees: Int, mirror: Boolean): PalmGrayImage {
        val turn = when (degrees) {
            90 -> 1
            180 -> 2
            270 -> 3
            else -> 0
        }
        if (turn == 0 && !mirror) return image
        val srcW = image.width
        val srcH = image.height
        val dstW = if (turn % 2 == 0) srcW else srcH
        val dstH = if (turn % 2 == 0) srcH else srcW
        val out = ByteArray(dstW * dstH)
        for (r in 0 until srcH) {
            for (c in 0 until srcW) {
                var x: Int
                val z: Int
                when (turn) {
                    1 -> {
                        x = srcH - 1 - r
                        z = c
                    }
                    2 -> {
                        x = srcW - 1 - c
                        z = srcH - 1 - r
                    }
                    3 -> {
                        x = r
                        z = srcW - 1 - c
                    }
                    else -> {
                        x = c
                        z = r
                    }
                }
                if (mirror) x = dstW - 1 - x
                out[z * dstW + x] = image.y[r * srcW + c]
            }
        }
        return PalmGrayImage(out, dstW, dstH)
    }
}
