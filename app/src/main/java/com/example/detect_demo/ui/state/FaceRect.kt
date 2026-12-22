package com.example.detect_demo.ui.state

data class FaceRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val frameWidth: Int,
    val frameHeight: Int,
)
