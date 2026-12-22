package com.example.detect_demo.data.model

data class PalmCameraSession(
    val opened: Boolean = false,
    val previewWidth: Int = 0,
    val previewHeight: Int = 0,
    val sensorOrientation: Int = 0,
    val lensFacing: Int = 0,
    val error: CameraError? = null,
)
