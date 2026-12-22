package com.example.detect_demo.ui.state

data class RegisterUiState(
    val photoPath: String? = null,
    val isSaving: Boolean = false,
    val palmEnrollOpen: Boolean = false,
    val palmEnrolling: Boolean = false,
    val palmCaptured: Boolean = false,
    val palmMessage: String? = null,
    val palmError: String? = null,
    val palmAuthOpen: Boolean = false,
    val palmAuthMessage: String = "",
    val palmAuthBusy: Boolean = false,
    val fingerprintEnrollOpen: Boolean = false,
    val fingerprintEnrolling: Boolean = false,
    val fingerprintCaptured: Boolean = false,
    val fingerprintIndex: Int = 0,
    val fingerprintMessage: String? = null,
    val previewWidth: Int = 0,
    val previewHeight: Int = 0,
    val sensorOrientation: Int = 0,
    val lensFacing: Int = 0,
    val errorMessage: String? = null,
)
