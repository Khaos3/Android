package com.example.detect_demo.data.model

data class PalmRegisterPreview(
    val session: PalmCameraSession = PalmCameraSession(),
    val sdkReady: Boolean = false,
    val message: String = "",
    val enrolling: Boolean = false,
    val progress: Int = 0,
    val total: Int = 0,
    val finished: Boolean = false,
    val success: Boolean = false,
)
