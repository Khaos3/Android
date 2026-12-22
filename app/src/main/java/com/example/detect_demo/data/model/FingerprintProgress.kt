package com.example.detect_demo.data.model

data class FingerprintProgress(
    val message: String,
    val step: Int = 0,
    val total: Int = 0,
    val index: Int = 0,
    val finished: Boolean = false,
    val success: Boolean = false,
)
