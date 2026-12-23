package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.FaceVerifyAP1.DetectApplication
import com.FaceVerifyAP1.domain.DeletePersonUseCase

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
