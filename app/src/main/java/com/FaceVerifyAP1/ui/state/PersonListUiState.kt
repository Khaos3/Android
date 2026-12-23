package com.FaceVerifyAP1.ui.state

import com.FaceVerifyAP1.data.model.PersonSummary

data class PersonListUiState(
    val people: List<PersonSummary> = emptyList(),
)
