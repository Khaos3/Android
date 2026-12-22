package com.example.detect_demo.data.model

data class PalmIdentifyUpdate(
    val message: String,
    val matched: Boolean = false,
    val userId: Long? = null,
    val palmIndex: Int = 0,
    val status: Int = 0,
)
