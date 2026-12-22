package com.example.detect_demo.ui.state

sealed interface MainEvent {
    data object OpenMenu : MainEvent
    data object OpenRegister : MainEvent
}
