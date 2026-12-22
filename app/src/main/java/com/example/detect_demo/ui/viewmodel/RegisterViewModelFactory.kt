package com.example.detect_demo.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.detect_demo.DetectApplication
import com.example.detect_demo.data.repository.PalmCameraRepositoryImpl
import com.example.detect_demo.data.repository.PalmRegisterRepository
import com.example.detect_demo.data.source.PalmCameraLocalDataSource
import com.example.detect_demo.domain.CheckRegisterPhotoUseCase
import com.example.detect_demo.domain.RegisterPersonUseCase

class RegisterViewModelFactory(
    private val app: DetectApplication,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RegisterViewModel::class.java)) {
            val palmRegister = PalmRegisterRepository(
                camera = PalmCameraRepositoryImpl(PalmCameraLocalDataSource(app)),
                sdk = app.palmSdk,
            )
            val registerPerson = RegisterPersonUseCase(app.faceSdk, app.people, palmRegister, app.palmSdk)
            val checkPhoto = CheckRegisterPhotoUseCase(app.faceSdk)
            @Suppress("UNCHECKED_CAST")
            return RegisterViewModel(
                photos = app.photos,
                checkPhoto = checkPhoto,
                registerPerson = registerPerson,
                palmRegister = palmRegister,
                palmSdk = app.palmSdk,
                fingerprints = app.fingerprints,
                wiegand = app.wiegand,
                people = app.people,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
