package com.example.detect_demo.data.repository

import com.example.detect_demo.data.model.FingerprintMatch
import com.example.detect_demo.data.model.FingerprintProgress
import com.example.detect_demo.data.source.FingerprintDeviceDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transform

class FingerprintRepository(
    private val device: FingerprintDeviceDataSource,
    private val people: PersonRepository,
) {
    fun enroll(): Flow<FingerprintProgress> = device.enroll()

    fun identify(): Flow<FingerprintMatch> = device.identify().transform { match ->
        emit(resolve(match))
    }

    suspend fun remove(index: Int) = device.remove(index)

    private suspend fun resolve(match: FingerprintMatch): FingerprintMatch {
        if (match.index < 0) return match
        if (match.index == 0) return match.copy(message = "请重新按压")
        val person = people.findByFingerprint(match.index) ?: return match.copy(message = "指纹未登记")
        return match.copy(matched = true, name = person.name, message = "请通行")
    }
}
