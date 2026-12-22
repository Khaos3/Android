package com.example.detect_demo.ui.state

data class MainUiState(
    val isLoading: Boolean = false,
    val rgbOpened: Boolean = false,
    val irOpened: Boolean = false,
    val previewWidth: Int = 0,
    val previewHeight: Int = 0,
    val sensorOrientation: Int = 0,
    val lensFacing: Int = 0,
    val phase: RecognitionPhase = RecognitionPhase.OPENING,
    val title: String = "",
    val subtitle: String = "",
    val errorMessage: String? = null,
    val face: FaceRect? = null,
    val palmAuthOpen: Boolean = false,
    val palmAuthMessage: String = "",
    val palmAuthBusy: Boolean = false,
)
