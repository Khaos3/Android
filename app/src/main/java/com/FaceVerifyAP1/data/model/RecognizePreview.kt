package com.FaceVerifyAP1.data.model

data class RecognizePreview(
    val face: FacePreview = FacePreview(),
    val palmVisible: Boolean = false,
    val palmMessage: String = "",
    val palmMatched: Boolean = false,
    val palmName: String? = null,
    val palmNumber: String? = null,
)
