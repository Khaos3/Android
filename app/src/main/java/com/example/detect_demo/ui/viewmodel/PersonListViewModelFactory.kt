package com.example.detect_demo.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.detect_demo.DetectApplication
import com.example.detect_demo.domain.DeletePersonUseCase

class PersonListViewModelFactory(
    private val app: DetectApplication,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PersonListViewModel::class.java)) {
            val deletePerson = DeletePersonUseCase(
                app.people,
                app.photos,
                app.faceSdk,
                app.palmSdk,
                app.fingerprints,
            )
            @Suppress("UNCHECKED_CAST")
            return PersonListViewModel(app.people, deletePerson) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
