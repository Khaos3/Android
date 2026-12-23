package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.FaceVerifyAP1.ui.state.AdminMenuEvent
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

    fun onAccessControlClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenAccessControl)
    }

    fun onAttendanceClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenAttendance)
    }

    fun onCommunicationClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenCommunication)
    }

    fun onSystemSettingsClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenSystemSettings)
    }

    fun onSystemInfoClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenSystemInfo)
    }

    fun onDataManageClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenDataManage)
    }

    fun onExportRecordsClicked() {
        eventsFlow.tryEmit(AdminMenuEvent.OpenExportRecords)
    }
}
