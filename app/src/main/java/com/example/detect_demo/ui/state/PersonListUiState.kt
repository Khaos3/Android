package com.example.detect_demo.ui.state

import com.example.detect_demo.data.model.PersonSummary

data class PersonListUiState(
    val people: List<PersonSummary> = emptyList(),
)
