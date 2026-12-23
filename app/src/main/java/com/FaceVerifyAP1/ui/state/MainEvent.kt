package com.FaceVerifyAP1.ui.state

sealed interface MainEvent {
    data object OpenMenu : MainEvent
    data object OpenRegister : MainEvent
}
