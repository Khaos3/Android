package com.example.detect_demo.data.model

sealed interface PalmCameraUpdate {
    data class SessionChanged(val session: PalmCameraSession) : PalmCameraUpdate

    data class Frame(val image: PalmGrayImage) : PalmCameraUpdate
}

data class PalmGrayImage(
    val y: ByteArray,
    val width: Int,
    val height: Int,
)
