package com.example.detect_demo.data.model

data class PalmEnrollUpdate(
    val message: String,
    val progress: Int = 0,
    val total: Int = 0,
    val finished: Boolean = false,
    val success: Boolean = false,
    val status: Int = 0,
)

data class PalmSdkStatus(
    val ready: Boolean = false,
    val needsAuth: Boolean = false,
    val message: String = "",
)
