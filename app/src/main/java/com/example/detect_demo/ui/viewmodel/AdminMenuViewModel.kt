package com.example.detect_demo.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.detect_demo.ui.state.AdminMenuEvent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class AdminMenuViewModel : ViewModel() {
    private val eventsFlow = MutableSharedFlow<AdminMenuEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<AdminMenuEvent> = eventsFlow.asSharedFlow()

    fun onUserManagerClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenUserManager)
    }
}
