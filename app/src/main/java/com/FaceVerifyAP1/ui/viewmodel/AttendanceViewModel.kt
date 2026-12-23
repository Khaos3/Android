package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.FaceVerifyAP1.ui.state.AttendanceUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AttendanceViewModel : ViewModel() {
    private val uiStateFlow = MutableStateFlow(AttendanceUiState())
    val uiState: StateFlow<AttendanceUiState> = uiStateFlow.asStateFlow()

    fun onRulesClicked() {
        uiStateFlow.update { it.copy(showRecords = false) }
    }

    fun onRecordsClicked() {
        uiStateFlow.update { it.copy(showRecords = true) }
    }
}
