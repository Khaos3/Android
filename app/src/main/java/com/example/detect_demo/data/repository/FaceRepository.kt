package com.example.detect_demo.data.repository

import android.graphics.SurfaceTexture
import com.example.detect_demo.data.model.CameraOrientation
import com.example.detect_demo.data.model.CameraSession
import com.example.detect_demo.data.model.CameraUpdate
import com.example.detect_demo.data.model.FacePreview
import com.example.detect_demo.data.model.LiveVerdict
import com.example.detect_demo.data.model.YuvFrame
import com.example.detect_demo.data.source.FaceSdkDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch

class FaceRepository(
    private val camera: CameraRepository,
    private val sdk: FaceSdkDataSource,
    private val people: PersonRepository,
) {
    fun observe(preview: SurfaceTexture, displayRotation: StateFlow<Int>): Flow<FacePreview> = channelFlow {
        val slot = DetectSlot()
        val frames = Channel<YuvFrame>(Channel.CONFLATED)
        val upstream = launch {
            try {
                camera.observe(preview).collect { update ->
                    when (update) {
                        is CameraUpdate.SessionChanged -> {
                            slot.session = update.session
                            if (update.session.rgbOpened && slot.sdkCode == null) {
                                slot.sdkCode = sdk.open()
                                if (slot.sdkCode == 0) sdk.setEnrolled(people.roster())
                            }
                            send(
                                FacePreview(
                                    session = slot.session,
                                    sdkCode = slot.sdkCode,
                                    face = null,
                                ),
                            )
                        }
                        is CameraUpdate.RgbFrame -> frames.trySend(update.frame)
                        is CameraUpdate.IrFrame -> slot.irFrame = update.frame
                    }
                }
            } finally {
                frames.close()
            }
        }
        try {
            for (frame in frames) {
                val code = slot.sdkCode
                if (code != 0) continue
                val session = slot.session
                val face = sdk.detect(
                    frame = frame,
                    rotate = CameraOrientation.degrees(
                        displayRotation.value,
                        session.sensorOrientation,
                        session.lensFacing,
                    ),
                    mirror = CameraOrientation.mirror(session.lensFacing),
                    color = true,
                )
                val irFrame = slot.irFrame
                if (irFrame == null) {
                    sdk.clearIr()
                } else {
                    sdk.detect(
                        frame = irFrame,
                        rotate = CameraOrientation.degrees(
                            displayRotation.value,
                            session.irSensorOrientation,
                            session.irLensFacing,
                        ),
                        mirror = CameraOrientation.mirror(session.irLensFacing),
                        color = false,
                    )
                }
                val live = sdk.live()
                val feature = if (live.verdict == LiveVerdict.LIVE) sdk.feature() else null
                val match = if (feature == null) null else sdk.match(feature)
                send(
                    FacePreview(
                        session = slot.session,
                        sdkCode = code,
                        face = face,
                        frameChecked = true,
                        live = live,
                        feature = feature,
                        match = match,
                    ),
                )
            }
        } finally {
            upstream.cancel()
        }
    }.onCompletion { sdk.close() }
        .flowOn(Dispatchers.Default)

    private class DetectSlot {
        @Volatile
        var session = CameraSession()

        @Volatile
        var sdkCode: Int? = null

        @Volatile
        var irFrame: YuvFrame? = null
    }
}
