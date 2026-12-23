package com.FaceVerifyAP1.data.repository

import android.graphics.SurfaceTexture
import com.FaceVerifyAP1.data.model.CameraUpdate
import com.FaceVerifyAP1.data.source.CameraLocalDataSource
import kotlinx.coroutines.flow.Flow

class CameraRepositoryImpl(
    private val local: CameraLocalDataSource,
) : CameraRepository {
    override fun observe(preview: SurfaceTexture): Flow<CameraUpdate> = local.observe(preview)

    override fun adjustExposure(brighter: Boolean) {
        local.adjustExposure(brighter)
    }

    override fun restoreExposure() {
        local.restoreExposure()
    }
}
