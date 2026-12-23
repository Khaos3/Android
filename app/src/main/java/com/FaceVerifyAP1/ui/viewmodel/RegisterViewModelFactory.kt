package com.FaceVerifyAP1.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.FaceVerifyAP1.DetectApplication
import com.FaceVerifyAP1.data.repository.PalmCameraRepositoryImpl
import com.FaceVerifyAP1.data.repository.PalmRegisterRepository
import com.FaceVerifyAP1.data.source.PalmCameraLocalDataSource
import com.FaceVerifyAP1.domain.CheckRegisterPhotoUseCase
import com.FaceVerifyAP1.domain.RegisterPersonUseCase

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
