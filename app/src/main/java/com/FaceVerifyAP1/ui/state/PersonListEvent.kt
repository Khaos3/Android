package com.FaceVerifyAP1.ui.state

sealed interface PersonListEvent {
    data object OpenRegister : PersonListEvent
}
