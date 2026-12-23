package com.FaceVerifyAP1.data.repository

import android.graphics.SurfaceTexture
import com.FaceVerifyAP1.data.model.CameraUpdate
import kotlinx.coroutines.flow.Flow

interface CameraRepository {
    fun observe(preview: SurfaceTexture): Flow<CameraUpdate>
    fun adjustExposure(brighter: Boolean)
    fun restoreExposure()
}
