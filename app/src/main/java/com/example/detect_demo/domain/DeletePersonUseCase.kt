package com.example.detect_demo.domain

import com.example.detect_demo.data.repository.FingerprintRepository
import com.example.detect_demo.data.repository.PersonRepository
import com.example.detect_demo.data.source.FaceSdkDataSource
import com.example.detect_demo.data.source.PalmSdkDataSource
import com.example.detect_demo.data.source.RegisterPhotoStore

class DeletePersonUseCase(
    private val people: PersonRepository,
    private val photos: RegisterPhotoStore,
    private val sdk: FaceSdkDataSource,
    private val palmSdk: PalmSdkDataSource,
    private val fingerprints: FingerprintRepository,
) {
    suspend operator fun invoke(number: String) {
        val removed = people.delete(number) ?: return
        photos.delete(removed.photoPath)
        sdk.setEnrolled(people.roster())
        if (removed.palmEnrolled) {
            removed.number.toLongOrNull()?.let { palmSdk.deleteUser(it) }
        }
        if (removed.fingerprintIndex > 0) fingerprints.remove(removed.fingerprintIndex)
    }
}
