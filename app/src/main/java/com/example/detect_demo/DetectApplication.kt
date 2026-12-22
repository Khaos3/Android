package com.example.detect_demo

import android.app.Application
import com.example.detect_demo.data.repository.PersonRepository
import com.example.detect_demo.data.repository.PersonRepositoryImpl
import com.example.detect_demo.data.repository.FingerprintRepository
import com.example.detect_demo.data.repository.WiegandRepository
import com.example.detect_demo.data.source.FaceSdkDataSource
import com.example.detect_demo.data.source.FingerprintDeviceDataSource
import com.example.detect_demo.data.source.FingerprintLocalDataSource
import com.example.detect_demo.data.source.PalmSdkDataSource
import com.example.detect_demo.data.source.PersonLocalDataSource
import com.example.detect_demo.data.source.RegisterPhotoStore
import com.example.detect_demo.data.source.WiegandLocalDataSource

class DetectApplication : Application() {
    val faceSdk: FaceSdkDataSource by lazy { FaceSdkDataSource(this) }
    val palmSdk: PalmSdkDataSource by lazy { PalmSdkDataSource(this) }
    val photos: RegisterPhotoStore by lazy { RegisterPhotoStore(this) }
    val people: PersonRepository by lazy { PersonRepositoryImpl(PersonLocalDataSource(this)) }
    val fingerprints: FingerprintRepository by lazy {
        val records = FingerprintLocalDataSource(this)
        FingerprintRepository(FingerprintDeviceDataSource(records), people)
    }
    val wiegand: WiegandRepository by lazy {
        WiegandRepository(WiegandLocalDataSource(), people)
    }

    override fun onCreate() {
        super.onCreate()
        wiegand.start()
    }
}
