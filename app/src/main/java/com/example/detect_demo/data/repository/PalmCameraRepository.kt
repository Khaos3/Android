package com.example.detect_demo.data.repository

import android.graphics.SurfaceTexture
import com.example.detect_demo.data.model.PalmCameraUpdate
import kotlinx.coroutines.flow.Flow

interface PalmCameraRepository {
    fun observe(preview: SurfaceTexture, captureFrames: Boolean = false): Flow<PalmCameraUpdate>
    fun adjustExposure(brighter: Boolean)
    fun restoreExposure()
}
