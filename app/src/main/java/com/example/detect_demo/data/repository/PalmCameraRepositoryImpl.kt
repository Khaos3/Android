package com.example.detect_demo.data.repository

import android.graphics.SurfaceTexture
import com.example.detect_demo.data.model.PalmCameraUpdate
import com.example.detect_demo.data.source.PalmCameraLocalDataSource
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
