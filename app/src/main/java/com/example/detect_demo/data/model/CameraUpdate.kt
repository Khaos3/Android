package com.example.detect_demo.data.model

sealed interface CameraUpdate {
    data class SessionChanged(val session: CameraSession) : CameraUpdate

    data class RgbFrame(val frame: YuvFrame) : CameraUpdate

    data class IrFrame(val frame: YuvFrame) : CameraUpdate
}

data class YuvFrame(
    val data: ByteArray,
    val width: Int,
    val height: Int,
    val format: Int,
)
