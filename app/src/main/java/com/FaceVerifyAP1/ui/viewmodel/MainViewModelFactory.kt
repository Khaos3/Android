package com.FaceVerifyAP1.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.FaceVerifyAP1.data.repository.CameraRepositoryImpl
import com.FaceVerifyAP1.data.repository.RecognizeRepository
import com.FaceVerifyAP1.data.source.CameraLocalDataSource
import com.FaceVerifyAP1.DetectApplication

class MainViewModelFactory(
    private val appContext: Context,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            val app = appContext.applicationContext as DetectApplication
            val source = CameraLocalDataSource(appContext)
            val repository = RecognizeRepository(
                camera = CameraRepositoryImpl(source),
                faceSdk = app.faceSdk,
                palmSdk = app.palmSdk,
                people = app.people,
            )
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, app.fingerprints, app.wiegand, app.palmSdk) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
