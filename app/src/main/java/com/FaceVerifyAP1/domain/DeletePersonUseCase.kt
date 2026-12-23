package com.FaceVerifyAP1.domain

import com.FaceVerifyAP1.data.repository.FingerprintRepository
import com.FaceVerifyAP1.data.repository.PersonRepository
import com.FaceVerifyAP1.data.source.FaceSdkDataSource
import com.FaceVerifyAP1.data.source.PalmSdkDataSource
import com.FaceVerifyAP1.data.source.RegisterPhotoStore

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
