package com.example.detect_demo.ui.utils

import android.graphics.RectF
import com.example.detect_demo.data.model.CameraOrientation
import com.example.detect_demo.ui.state.FaceRect

object FaceBoxMapper {
    fun toViewRect(
        face: FaceRect,
        previewWidth: Int,
        previewHeight: Int,
        displayRotation: Int,
        sensorOrientation: Int,
        lensFacing: Int,
        viewWidth: Int,
        viewHeight: Int,
    ): RectF? {
        if (previewWidth <= 0 || previewHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return null
        if (face.frameWidth <= 0 || face.frameHeight <= 0) return null
        val rotate = CameraOrientation.degrees(displayRotation, sensorOrientation, lensFacing)
        val (scaleX, scaleY) = PreviewTransform.coverScale(
            viewWidth = viewWidth,
            viewHeight = viewHeight,
            previewWidth = previewWidth,
            previewHeight = previewHeight,
            displayRotation = displayRotation,
            sensorOrientation = sensorOrientation,
            lensFacing = lensFacing,
        )
        val surfaceWidth = viewWidth * scaleX
        val surfaceHeight = viewHeight * scaleY
        val offsetX = (surfaceWidth - viewWidth) / 2f
        val offsetY = (surfaceHeight - viewHeight) / 2f
        val rawWidth = if (rotate == 90 || rotate == 270) face.frameHeight else face.frameWidth
        val rawHeight = if (rotate == 90 || rotate == 270) face.frameWidth else face.frameHeight
        if (rawWidth <= 0 || rawHeight <= 0) return null
        var boxWidth = (face.right - face.left).toFloat()
        var boxHeight = (face.bottom - face.top).toFloat()
        if (rotate == 0 || rotate == 180) {
            boxWidth = boxWidth * previewWidth * rawHeight / (previewHeight * rawWidth)
        } else {
            boxHeight = boxHeight * previewHeight * rawWidth / (previewWidth * rawHeight)
        }
        boxWidth *= BOX_SCALE
        boxHeight *= BOX_SCALE
        val centerX = (face.left + face.right) / 2f
        val centerY = (face.top + face.bottom) / 2f
        val left = (centerX - boxWidth / 2f) * surfaceWidth / face.frameWidth - offsetX
        val top = (centerY - boxHeight / 2f) * surfaceHeight / face.frameHeight - offsetY
        val right = (centerX + boxWidth / 2f) * surfaceWidth / face.frameWidth - offsetX
        val bottom = (centerY + boxHeight / 2f) * surfaceHeight / face.frameHeight - offsetY
        return RectF(left, top, right, bottom)
    }

    private const val BOX_SCALE = 0.85f
}
