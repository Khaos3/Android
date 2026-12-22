package com.example.detect_demo.data.model

data class DetectedFace(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val frameWidth: Int,
    val frameHeight: Int,
)

data class FacePreview(
    val session: CameraSession = CameraSession(),
    val sdkCode: Int? = null,
    val face: DetectedFace? = null,
    val frameChecked: Boolean = false,
    val live: LiveResult? = null,
    val feature: ByteArray? = null,
    val match: FaceMatch? = null,
)

data class FaceMatch(
    val name: String,
    val number: String,
    val score: Int,
)

enum class LiveVerdict {
    LIVE,
    UNSURE,
    NOT_LIVE,
    FAILED,
    LOOK_AT_CAMERA,
}

data class LiveResult(
    val verdict: LiveVerdict,
    val colorScore: Int = 0,
    val irScore: Int = 0,
)
