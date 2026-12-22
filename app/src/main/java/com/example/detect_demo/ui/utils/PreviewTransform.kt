package com.example.detect_demo.ui.utils

import android.graphics.Matrix
import android.graphics.RectF
import android.view.Surface
import com.example.detect_demo.data.model.CameraOrientation

object PreviewTransform {
    fun matrix(
        viewWidth: Int,
        viewHeight: Int,
        previewWidth: Int,
        previewHeight: Int,
        displayRotation: Int,
        sensorOrientation: Int,
        lensFacing: Int,
    ): Matrix {
        val matrix = Matrix()
        if (viewWidth <= 0 || viewHeight <= 0 || previewWidth <= 0 || previewHeight <= 0) return matrix
        val (scaleX, scaleY) = coverScale(
            viewWidth,
            viewHeight,
            previewWidth,
            previewHeight,
            displayRotation,
            sensorOrientation,
            lensFacing,
        )
        val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()
        if (displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270) {
            val bufferRect = RectF(0f, 0f, previewHeight.toFloat(), previewWidth.toFloat())
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            matrix.postScale(scaleX, scaleY, centerX, centerY)
            matrix.postRotate(90f * (displayRotation - 2), centerX, centerY)
        } else {
            matrix.postScale(scaleX, scaleY, centerX, centerY)
            if (displayRotation == Surface.ROTATION_180) matrix.postRotate(180f, centerX, centerY)
        }
        return matrix
    }

    fun coverScale(
        viewWidth: Int,
        viewHeight: Int,
        previewWidth: Int,
        previewHeight: Int,
        displayRotation: Int,
        sensorOrientation: Int,
        lensFacing: Int,
    ): Pair<Float, Float> {
        if (viewWidth <= 0 || viewHeight <= 0 || previewWidth <= 0 || previewHeight <= 0) return 1f to 1f
        val rotate = CameraOrientation.degrees(displayRotation, sensorOrientation, lensFacing)
        var scaleX = 1f
        var scaleY = 1f
        val viewRatio = viewWidth.toFloat() / viewHeight
        if (rotate == 0 || rotate == 180) {
            val previewRatio = previewWidth.toFloat() / previewHeight
            if (viewRatio > previewRatio) {
                scaleY = viewWidth * previewHeight.toFloat() / (viewHeight * previewWidth)
            } else {
                scaleX = viewHeight * previewWidth.toFloat() / (viewWidth * previewHeight)
            }
        } else {
            val previewRatio = previewHeight.toFloat() / previewWidth
            if (viewRatio > previewRatio) {
                scaleY = viewWidth * previewWidth.toFloat() / (viewHeight * previewHeight)
            } else {
                scaleX = viewHeight * previewHeight.toFloat() / (viewWidth * previewWidth)
            }
        }
        return scaleX to scaleY
    }
}
