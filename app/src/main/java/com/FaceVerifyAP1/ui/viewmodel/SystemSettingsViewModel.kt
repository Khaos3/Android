package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.FaceVerifyAP1.ui.state.SystemSettingsTab
import com.FaceVerifyAP1.ui.state.SystemSettingsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SystemSettingsViewModel : ViewModel() {
    private val uiStateFlow = MutableStateFlow(SystemSettingsUiState())
    val uiState: StateFlow<SystemSettingsUiState> = uiStateFlow.asStateFlow()

    fun onLocalClicked() {
        uiStateFlow.update { it.copy(tab = SystemSettingsTab.Local) }
    }

    fun onAdvancedClicked() {
        uiStateFlow.update { it.copy(tab = SystemSettingsTab.Advanced) }
    }

    fun onAdsClicked() {
        uiStateFlow.update { it.copy(tab = SystemSettingsTab.Ads) }
    }
}
