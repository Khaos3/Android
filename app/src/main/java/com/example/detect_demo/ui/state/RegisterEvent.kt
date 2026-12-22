package com.example.detect_demo.ui.state

sealed interface RegisterEvent {
    data object CapturePhoto : RegisterEvent
    data object Saved : RegisterEvent
}
