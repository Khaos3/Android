package com.example.detect_demo.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.detect_demo.data.repository.PersonRepository
import com.example.detect_demo.domain.DeletePersonUseCase
import com.example.detect_demo.ui.state.PersonListEvent
import com.example.detect_demo.ui.state.PersonListUiState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PersonListViewModel(
    private val people: PersonRepository,
    private val deletePerson: DeletePersonUseCase,
) : ViewModel() {
    private val state = MutableStateFlow(PersonListUiState())
    val uiState: StateFlow<PersonListUiState> = state
    private val eventsFlow = MutableSharedFlow<PersonListEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<PersonListEvent> = eventsFlow.asSharedFlow()

    fun refresh() {
        viewModelScope.launch {
            state.update { it.copy(people = people.summaries()) }
        }
    }

    fun onAddClicked() {
        eventsFlow.tryEmit(PersonListEvent.OpenRegister)
    }

    fun onDeleteClicked(number: String) {
        viewModelScope.launch {
            deletePerson(number)
            state.update { it.copy(people = people.summaries()) }
        }
    }
}
