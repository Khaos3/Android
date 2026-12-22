package com.example.detect_demo.ui.state

sealed interface AdminMenuEvent {
    data object OpenUserManager : AdminMenuEvent
}
