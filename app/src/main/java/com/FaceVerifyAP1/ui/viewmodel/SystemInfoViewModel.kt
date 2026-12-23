package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.FaceVerifyAP1.ui.state.SystemInfoUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SystemInfoViewModel : ViewModel() {
    private val uiStateFlow = MutableStateFlow(SystemInfoUiState())
    val uiState: StateFlow<SystemInfoUiState> = uiStateFlow.asStateFlow()

    fun onCapacityClicked() {
        uiStateFlow.update { it.copy(showDevice = false) }
    }

    fun onDeviceClicked() {
        uiStateFlow.update { it.copy(showDevice = true) }
    }
}
