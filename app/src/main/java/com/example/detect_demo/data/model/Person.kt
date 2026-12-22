package com.example.detect_demo.data.model

data class PersonRoster(
    val generation: Long,
    val people: List<Person>,
)

data class PersonSummary(
    val name: String,
    val number: String,
    val photoPath: String,
)

data class Person(
    val name: String,
    val number: String,
    val photoPath: String,
    val feature: ByteArray,
    val palmEnrolled: Boolean = false,
    val fingerprintIndex: Int = 0,
    val cardNumber: String = "",
)

enum class PhotoQualityIssue {
    SMALL_FACE,
    POSTURE,
    HALF_FACE,
    BLUR,
    BRIGHT,
    LIGHT,
    EYES_CLOSED,
    CHECK_FAILED,
}

sealed class PhotoFeature {
    data object Accepted : PhotoFeature()
    data class Ready(val bytes: ByteArray) : PhotoFeature()
    data object NoFace : PhotoFeature()
    data object Masked : PhotoFeature()
    data object Invalid : PhotoFeature()
    data class PoorQuality(val issue: PhotoQualityIssue) : PhotoFeature()
}
