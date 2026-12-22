package com.example.detect_demo.ui.state

sealed interface PersonListEvent {
    data object OpenRegister : PersonListEvent
}
