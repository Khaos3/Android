package com.FaceVerifyAP1.data.source

import com.FaceVerifyAP1.data.model.YuvFrame

object YuvScaler {
    fun scale(frame: YuvFrame, width: Int, height: Int, dest: ByteArray? = null): YuvFrame? {
        if (width <= 0 || height <= 0 || width % 2 != 0 || height % 2 != 0) return null
        if (frame.width <= 0 || frame.height <= 0) return null
        if (frame.width == width && frame.height == height) return frame
        val srcYSize = frame.width * frame.height
        if (frame.data.size < srcYSize + srcYSize / 2) return null
        val dstYSize = width * height
        val needed = dstYSize + dstYSize / 2
        val out = if (dest != null && dest.size >= needed) dest else ByteArray(needed)
        scalePlane(frame.data, 0, frame.width, frame.height, out, 0, width, height)
        if (frame.format == 0) {
            val srcChromaWidth = frame.width / 2
            val srcChromaHeight = frame.height / 2
            val dstChromaWidth = width / 2
            val dstChromaHeight = height / 2
            val srcChromaSize = srcChromaWidth * srcChromaHeight
            val dstChromaSize = dstChromaWidth * dstChromaHeight
            scalePlane(
                frame.data,
                srcYSize,
                srcChromaWidth,
                srcChromaHeight,
                out,
                dstYSize,
                dstChromaWidth,
                dstChromaHeight,
            )
            scalePlane(
                frame.data,
                srcYSize + srcChromaSize,
                srcChromaWidth,
                srcChromaHeight,
                out,
                dstYSize + dstChromaSize,
                dstChromaWidth,
                dstChromaHeight,
            )
        } else {
            scaleNv21Chroma(frame, out, width, height)
        }
        return YuvFrame(out, width, height, frame.format)
    }

    private fun scalePlane(
        src: ByteArray,
        srcOffset: Int,
        srcWidth: Int,
        srcHeight: Int,
        dst: ByteArray,
        dstOffset: Int,
        dstWidth: Int,
        dstHeight: Int,
    ) {
        for (y in 0 until dstHeight) {
            val srcY = y * srcHeight / dstHeight
            val srcRow = srcOffset + srcY * srcWidth
            val dstRow = dstOffset + y * dstWidth
            for (x in 0 until dstWidth) {
                dst[dstRow + x] = src[srcRow + x * srcWidth / dstWidth]
            }
        }
    }

    private fun scaleNv21Chroma(
        frame: YuvFrame,
        out: ByteArray,
        width: Int,
        height: Int,
    ) {
        val srcYSize = frame.width * frame.height
        val dstYSize = width * height
        val srcChromaHeight = frame.height / 2
        val dstChromaHeight = height / 2
        val srcChromaWidth = frame.width / 2
        val dstChromaWidth = width / 2
        for (y in 0 until dstChromaHeight) {
            val srcY = y * srcChromaHeight / dstChromaHeight
            val srcRow = srcYSize + srcY * frame.width
            val dstRow = dstYSize + y * width
            for (x in 0 until dstChromaWidth) {
                val srcX = x * srcChromaWidth / dstChromaWidth
                val srcIndex = srcRow + srcX * 2
                val dstIndex = dstRow + x * 2
                out[dstIndex] = frame.data[srcIndex]
                out[dstIndex + 1] = frame.data[srcIndex + 1]
            }
        }
    }
}
