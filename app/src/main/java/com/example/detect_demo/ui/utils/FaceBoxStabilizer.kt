package com.example.detect_demo.ui.utils

import com.example.detect_demo.ui.state.FaceRect

class FaceBoxStabilizer {
    private var box: FaceRect? = null
    private var missed = 0

    fun current(): FaceRect? = box

    fun onFrame(face: FaceRect?): FaceRect? {
        if (face == null) {
            missed += 1
            if (missed >= MAX_MISSES) box = null
            return box
        }
        missed = 0
        val previous = box
        box = if (
            previous == null ||
            previous.frameWidth != face.frameWidth ||
            previous.frameHeight != face.frameHeight
        ) {
            face
        } else {
            blend(previous, face)
        }
        return box
    }

    private fun blend(previous: FaceRect, face: FaceRect): FaceRect {
        val previousCenterX = (previous.left + previous.right) / 2f
        val previousCenterY = (previous.top + previous.bottom) / 2f
        val centerX = (face.left + face.right) / 2f
        val centerY = (face.top + face.bottom) / 2f
        val previousWidth = (previous.right - previous.left).toFloat()
        val previousHeight = (previous.bottom - previous.top).toFloat()
        val width = (face.right - face.left).toFloat()
        val height = (face.bottom - face.top).toFloat()
        val smoothCenterX = previousCenterX + (centerX - previousCenterX) * NEW_WEIGHT
        val smoothCenterY = previousCenterY + (centerY - previousCenterY) * NEW_WEIGHT
        val smoothWidth = previousWidth + (width - previousWidth) * NEW_WEIGHT
        val smoothHeight = previousHeight + (height - previousHeight) * NEW_WEIGHT
        return FaceRect(
            left = (smoothCenterX - smoothWidth / 2f).toInt(),
            top = (smoothCenterY - smoothHeight / 2f).toInt(),
            right = (smoothCenterX + smoothWidth / 2f).toInt(),
            bottom = (smoothCenterY + smoothHeight / 2f).toInt(),
            frameWidth = face.frameWidth,
            frameHeight = face.frameHeight,
        )
    }

    private companion object {
        const val NEW_WEIGHT = 0.3f
        const val MAX_MISSES = 2
    }
}
