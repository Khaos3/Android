package com.example.detect_demo.data.model

data class CameraSession(
    val rgbOpened: Boolean = false,
    val irOpened: Boolean = false,
    val previewWidth: Int = 0,
    val previewHeight: Int = 0,
    val sensorOrientation: Int = 0,
    val lensFacing: Int = 0,
    val irSensorOrientation: Int = 0,
    val irLensFacing: Int = 0,
    val error: CameraError? = null,
)

enum class CameraError {
    NO_CAMERA,
    NO_IR,
    RGB_OPEN_FAILED,
    IR_OPEN_FAILED,
}
