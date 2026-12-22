package com.example.detect_demo.data.repository

import android.graphics.SurfaceTexture
import com.example.detect_demo.data.model.CameraUpdate
import kotlinx.coroutines.flow.Flow

interface CameraRepository {
    fun observe(preview: SurfaceTexture): Flow<CameraUpdate>
    fun adjustExposure(brighter: Boolean)
    fun restoreExposure()
}
