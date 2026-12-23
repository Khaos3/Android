package com.FaceVerifyAP1.data.repository

import android.graphics.SurfaceTexture
import com.FaceVerifyAP1.data.model.PalmCameraUpdate
import com.FaceVerifyAP1.data.source.PalmCameraLocalDataSource
import kotlinx.coroutines.flow.Flow

class PalmCameraRepositoryImpl(
    private val local: PalmCameraLocalDataSource,
) : PalmCameraRepository {
    override fun observe(preview: SurfaceTexture, captureFrames: Boolean): Flow<PalmCameraUpdate> {
        return local.observe(preview, captureFrames)
    }

    override fun adjustExposure(brighter: Boolean) {
        local.adjustExposure(brighter)
    }

    override fun restoreExposure() {
        local.restoreExposure()
    }
}
