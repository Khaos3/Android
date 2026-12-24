package com.FaceVerifyAP1.data.repository

import android.graphics.SurfaceTexture
import android.os.Process
import com.cyanovai.libpva.model.PvaStatus
import com.FaceVerifyAP1.data.model.CameraError
import com.FaceVerifyAP1.data.model.CameraOrientation
import com.FaceVerifyAP1.data.model.CameraSession
import com.FaceVerifyAP1.data.model.CameraUpdate
import com.FaceVerifyAP1.data.model.FaceMatch
import com.FaceVerifyAP1.data.model.FacePreview
import com.FaceVerifyAP1.data.model.LiveResult
import com.FaceVerifyAP1.data.model.LiveVerdict
import com.FaceVerifyAP1.data.model.RecognizePreview
import com.FaceVerifyAP1.data.model.YuvFrame
import com.FaceVerifyAP1.data.source.FaceSdkDataSource
import com.FaceVerifyAP1.data.source.PalmGrayConverter
import com.FaceVerifyAP1.data.source.PalmSdkDataSource
import com.FaceVerifyAP1.data.source.YuvScaler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch

class RecognizeRepository(
    private val camera: CameraRepository,
    private val faceSdk: FaceSdkDataSource,
    private val palmSdk: PalmSdkDataSource,
    private val people: PersonRepository,
) {
    fun observe(preview: SurfaceTexture, displayRotation: StateFlow<Int>): Flow<RecognizePreview> = channelFlow {
        val slot = DetectSlot()
        val rgbFrames = Channel<YuvFrame>(Channel.CONFLATED)
        val irFrames = Channel<YuvFrame>(Channel.CONFLATED)
        val upstream = launch {
            try {
                camera.observe(preview).catch {
                    slot.session = slot.session.copy(
                        rgbOpened = false,
                        irOpened = false,
                        error = CameraError.RGB_OPEN_FAILED,
                    )
                    send(slot.snapshot(FacePreview(session = slot.session, sdkCode = slot.sdkCode)))
                }.collect { update ->
                    when (update) {
                        is CameraUpdate.SessionChanged -> {
                            slot.session = update.session
                            if (update.session.rgbOpened && slot.sdkCode == null) {
                                val code = faceSdk.open()
                                if (code == 0) {
                                    faceSdk.setEnrolled(people.roster())
                                    faceSdk.warmup()
                                }
                                slot.sdkCode = code
                            }
                            send(slot.snapshot(FacePreview(session = slot.session, sdkCode = slot.sdkCode)))
                        }
                        is CameraUpdate.RgbFrame -> rgbFrames.trySend(update.frame)
                        is CameraUpdate.IrFrame -> {
                            slot.irFrame = update.frame
                            irFrames.trySend(update.frame)
                        }
                    }
                }
            } finally {
                rgbFrames.close()
                irFrames.close()
            }
        }
        val palmJob = launch(Dispatchers.IO) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            slot.palmReady = palmSdk.ensureReady().ready
            var lastPalmAt = 0L
            for (frame in irFrames) {
                if (!slot.palmReady || !slot.session.irOpened) continue
                val now = System.currentTimeMillis()
                if (now < slot.palmHoldUntil) continue
                if (now - lastPalmAt < DETECT_INTERVAL_MS) continue
                lastPalmAt = now
                if (slot.palmMatched) {
                    slot.palmMatched = false
                    slot.palmName = null
                    slot.palmNumber = null
                    send(slot.snapshot(slot.facePreview))
                }
                val gray = PalmGrayConverter.fromYuv(frame) ?: continue
                val session = slot.session
                val oriented = PalmGrayConverter.orient(
                    image = gray,
                    degrees = CameraOrientation.degrees(
                        displayRotation.value,
                        session.irSensorOrientation,
                        session.irLensFacing,
                    ),
                    mirror = CameraOrientation.mirror(session.irLensFacing),
                )
                val result = palmSdk.identify(oriented) ?: continue
                adjustExposure(result.status, result.message)
                val visible = palmVisible(result.status, result.message, result.matched)
                val registered = palmSdk.palmCount() > 0
                slot.palmVisible = visible
                slot.palmMessage = when {
                    !visible -> ""
                    !registered -> "请先注册掌静脉"
                    else -> result.message
                }
                if (visible && registered && result.matched && result.userId != null) {
                    val number = result.userId.toString()
                    val person = people.find(number)
                    slot.palmMatched = true
                    slot.palmName = person?.name
                    slot.palmNumber = number
                    slot.palmHoldUntil = now + PALM_HOLD_MS
                } else if (!visible) {
                    slot.palmMatched = false
                    slot.palmName = null
                    slot.palmNumber = null
                }
                send(slot.snapshot(slot.facePreview))
            }
        }
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            var lastFaceAt = 0L
            var lastCompareAt = 0L
            var heldFeature: ByteArray? = null
            var heldMatch: FaceMatch? = null
            var liveWarmed = false
            var scaledIr = ByteArray(0)
            for (frame in rgbFrames) {
                val now = System.currentTimeMillis()
                if (now - lastFaceAt < DETECT_INTERVAL_MS) continue
                lastFaceAt = now
                val code = slot.sdkCode
                if (code != 0) continue
                val session = slot.session
                val face = faceSdk.detect(
                    frame = frame,
                    rotate = CameraOrientation.degrees(
                        displayRotation.value,
                        session.sensorOrientation,
                        session.lensFacing,
                    ),
                    mirror = CameraOrientation.mirror(session.lensFacing),
                    color = true,
                )
                val live: LiveResult?
                val feature: ByteArray?
                val match: FaceMatch?
                val needIr = face != null || !liveWarmed
                val irFrame = slot.irFrame
                val faceIr = if (needIr && irFrame != null) {
                    val scaled = YuvScaler.scale(irFrame, frame.width, frame.height, scaledIr)
                    if (scaled != null && scaled.data !== irFrame.data) scaledIr = scaled.data
                    scaled
                } else {
                    null
                }
                if (faceIr == null) {
                    faceSdk.clearIr()
                } else {
                    faceSdk.detect(
                        frame = faceIr,
                        rotate = CameraOrientation.degrees(
                            displayRotation.value,
                            session.irSensorOrientation,
                            session.irLensFacing,
                        ),
                        mirror = CameraOrientation.mirror(session.irLensFacing),
                        color = false,
                    )
                }
                if (!liveWarmed && faceIr != null) {
                    liveWarmed = faceSdk.warmupLiveDetect()
                }
                if (face == null) {
                    faceSdk.clearIr()
                    live = faceSdk.live()
                    heldFeature = null
                    heldMatch = null
                    feature = null
                    match = null
                } else {
                    live = faceSdk.live()
                    if (live.verdict == LiveVerdict.LIVE) {
                        if (heldFeature == null || now - lastCompareAt >= COMPARE_INTERVAL_MS) {
                            lastCompareAt = now
                            heldFeature = faceSdk.feature()
                            heldMatch = heldFeature?.let(faceSdk::match)
                        }
                        feature = heldFeature
                        match = heldMatch
                    } else {
                        heldFeature = null
                        heldMatch = null
                        feature = null
                        match = null
                    }
                }
                val facePreview = FacePreview(
                    session = slot.session,
                    sdkCode = code,
                    face = face,
                    frameChecked = true,
                    live = live,
                    feature = feature,
                    match = match,
                )
                slot.facePreview = facePreview
                send(slot.snapshot(facePreview))
            }
        } finally {
            palmJob.cancel()
            upstream.cancel()
        }
    }.onCompletion {
        faceSdk.close()
        palmSdk.stopEnrollment()
    }.flowOn(Dispatchers.Default)

    private class DetectSlot {
        @Volatile
        var session = CameraSession()

        @Volatile
        var sdkCode: Int? = null

        @Volatile
        var irFrame: YuvFrame? = null

        @Volatile
        var palmReady = false

        @Volatile
        var palmVisible = false

        @Volatile
        var palmMessage = ""

        @Volatile
        var palmMatched = false

        @Volatile
        var palmName: String? = null

        @Volatile
        var palmNumber: String? = null

        @Volatile
        var palmHoldUntil = 0L

        @Volatile
        var facePreview = FacePreview()

        fun snapshot(face: FacePreview): RecognizePreview {
            return RecognizePreview(
                face = face,
                palmVisible = palmVisible,
                palmMessage = palmMessage,
                palmMatched = palmMatched,
                palmName = palmName,
                palmNumber = palmNumber,
            )
        }
    }

    private fun adjustExposure(status: Int, message: String) {
        when (status) {
            PvaStatus.STATUS_TOO_BRIGHT -> camera.adjustExposure(brighter = false)
            PvaStatus.STATUS_TOO_DARK -> camera.adjustExposure(brighter = true)
            PvaStatus.STATUS_INVALID -> camera.restoreExposure()
            else -> if (message == NO_PALM_HINT) camera.restoreExposure()
        }
    }

    private fun palmVisible(status: Int, message: String, matched: Boolean): Boolean {
        if (matched) return true
        if (message == NO_PALM_HINT) return false
        return status == PvaStatus.STATUS_OK ||
            status in PvaStatus.STATUS_TOO_LEFT..PvaStatus.STATUS_TOO_DARK ||
            status in PvaStatus.STATUS_TOO_RANGE..PvaStatus.STATUS_IMG_NOT_SAME
    }

    private companion object {
        const val PALM_HOLD_MS = 2_000L
        const val DETECT_INTERVAL_MS = 100L
        const val COMPARE_INTERVAL_MS = 300L
        const val NO_PALM_HINT = "请将一只手掌放在画面中央"
    }
}
