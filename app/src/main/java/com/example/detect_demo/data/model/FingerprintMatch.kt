package com.example.detect_demo.data.model

data class FingerprintMatch(
    val matched: Boolean = false,
    val index: Int = -1,
    val name: String = "",
    val message: String = "",
)
