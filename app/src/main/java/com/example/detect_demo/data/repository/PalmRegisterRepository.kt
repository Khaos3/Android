package com.example.detect_demo.data.repository

import android.graphics.SurfaceTexture
import com.example.detect_demo.data.model.CameraOrientation
import com.example.detect_demo.data.model.PalmCameraSession
import com.example.detect_demo.data.model.PalmCameraUpdate
import com.example.detect_demo.data.model.PalmEnrollUpdate
import com.example.detect_demo.data.model.PalmRegisterPreview
import com.cyanovai.libpva.model.PvaStatus
import com.example.detect_demo.data.source.PalmGrayConverter
import com.example.detect_demo.data.source.PalmSdkDataSource
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

class PalmRegisterRepository(
    private val camera: PalmCameraRepository,
    private val sdk: PalmSdkDataSource,
) {
    private val enrolling = AtomicBoolean(false)
    private val captureReset = AtomicBoolean(false)
    private val captureDiscard = AtomicBoolean(false)
    private val retainCapture = AtomicBoolean(false)

    fun observe(
        preview: SurfaceTexture,
        displayRotation: StateFlow<Int>,
    ): Flow<PalmRegisterPreview> = channelFlow {
        val slot = Slot()
        val sdkStatus = sdk.ensureReady()
        slot.sdkReady = sdkStatus.ready
        slot.message = sdkStatus.message
        send(slot.snapshot())
        val job = launch {
            camera.observe(preview, captureFrames = true).collect { update ->
                if (captureReset.compareAndSet(true, false)) {
                    slot.message = "请将手掌放入画面，并小幅移动"
                    slot.enrolling = true
                    slot.progress = 0
                    slot.total = 0
                    slot.finished = false
                    slot.success = false
                }
                if (captureDiscard.compareAndSet(true, false)) {
                    slot.message = "请重新点击录入采集掌静脉"
                    slot.enrolling = false
                    slot.progress = 0
                    slot.total = 0
                    slot.finished = false
                    slot.success = false
                    send(slot.snapshot())
                }
                when (update) {
                    is PalmCameraUpdate.SessionChanged -> {
                        slot.session = update.session
                        send(slot.snapshot())
                    }
                    is PalmCameraUpdate.Frame -> {
                        if (!slot.sdkReady) return@collect
                        if (!enrolling.get()) {
                            camera.restoreExposure()
                            return@collect
                        }
                        val session = slot.session
                        val oriented = PalmGrayConverter.orient(
                            image = update.image,
                            degrees = CameraOrientation.degrees(
                                displayRotation.value,
                                session.sensorOrientation,
                                session.lensFacing,
                            ),
                            mirror = CameraOrientation.mirror(session.lensFacing),
                        )
                        val result = sdk.enroll(oriented) ?: return@collect
                        adjustExposure(result.status, result.message, result.finished)
                        slot.message = result.message
                        slot.progress = result.progress
                        slot.total = result.total
                        slot.finished = result.finished
                        slot.success = result.success
                        slot.enrolling = !result.finished
                        if (result.finished) enrolling.set(false)
                        send(slot.snapshot())
                    }
                }
            }
        }
        try {
            job.join()
        } finally {
            enrolling.set(false)
            if (!(retainCapture.get() && slot.success)) {
                sdk.stopEnrollment()
            }
        }
    }

    private fun adjustExposure(status: Int, message: String, finished: Boolean) {
        when (status) {
            PvaStatus.STATUS_TOO_BRIGHT -> camera.adjustExposure(brighter = false)
            PvaStatus.STATUS_TOO_DARK -> camera.adjustExposure(brighter = true)
            PvaStatus.STATUS_INVALID -> camera.restoreExposure()
            else -> if (message == NO_PALM_HINT) camera.restoreExposure()
        }
        if (finished) camera.restoreExposure()
    }

    suspend fun startEnrollment(): PalmEnrollUpdate {
        retainCapture.set(false)
        captureReset.set(true)
        val result = sdk.startEnrollment()
        enrolling.set(!result.finished)
        return result
    }

    suspend fun commitEnrollment(userId: Long): PalmEnrollUpdate {
        return sdk.commitEnrollment(userId)
    }

    fun retainCapture() {
        retainCapture.set(true)
    }

    fun discardCapture() {
        retainCapture.set(false)
        captureDiscard.set(true)
        enrolling.set(false)
    }

    suspend fun stopEnrollment() {
        retainCapture.set(false)
        enrolling.set(false)
        sdk.stopEnrollment()
    }

    private class Slot {
        var session = PalmCameraSession()
        var sdkReady = false
        var message = ""
        var enrolling = false
        var progress = 0
        var total = 0
        var finished = false
        var success = false

        fun snapshot(): PalmRegisterPreview {
            return PalmRegisterPreview(
                session = session,
                sdkReady = sdkReady,
                message = message,
                enrolling = enrolling,
                progress = progress,
                total = total,
                finished = finished,
                success = success,
            )
        }
    }

    private companion object {
        const val NO_PALM_HINT = "请将一只手掌放在画面中央"
    }
}
