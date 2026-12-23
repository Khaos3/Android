package com.FaceVerifyAP1

import android.app.Application
import com.FaceVerifyAP1.data.repository.PersonRepository
import com.FaceVerifyAP1.data.repository.PersonRepositoryImpl
import com.FaceVerifyAP1.data.repository.FingerprintRepository
import com.FaceVerifyAP1.data.repository.WiegandRepository
import com.FaceVerifyAP1.data.source.FaceSdkDataSource
import com.FaceVerifyAP1.data.source.FingerprintDeviceDataSource
import com.FaceVerifyAP1.data.source.FingerprintLocalDataSource
import com.FaceVerifyAP1.data.source.PalmSdkDataSource
import com.FaceVerifyAP1.data.source.PersonLocalDataSource
import com.FaceVerifyAP1.data.source.RegisterPhotoStore
import com.FaceVerifyAP1.data.source.WiegandLocalDataSource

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
