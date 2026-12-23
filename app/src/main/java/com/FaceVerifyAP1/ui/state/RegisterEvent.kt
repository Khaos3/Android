package com.FaceVerifyAP1.ui.state

sealed interface RegisterEvent {
    data object CapturePhoto : RegisterEvent
    data object Saved : RegisterEvent
}
