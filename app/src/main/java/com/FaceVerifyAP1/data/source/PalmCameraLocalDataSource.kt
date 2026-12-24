package com.FaceVerifyAP1.data.source

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import com.FaceVerifyAP1.data.model.CameraError
import com.FaceVerifyAP1.data.model.PalmCameraSession
import com.FaceVerifyAP1.data.model.PalmCameraUpdate
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

class PalmCameraLocalDataSource(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val exposureLock = Any()
    private var active: ActiveCamera? = null

    @SuppressLint("MissingPermission")
    fun observe(
        previewTexture: SurfaceTexture,
        captureFrames: Boolean = false,
    ): Flow<PalmCameraUpdate> = callbackFlow {
        val manager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val thread = HandlerThread("PalmCameraBackground").apply { start() }
        val handler = Handler(thread.looper)
        val holder = CameraHolder()
        val closed = AtomicBoolean(false)
        val publishLock = Any()
        var current = PalmCameraSession()

        fun publish(block: (PalmCameraSession) -> PalmCameraSession) {
            val next = synchronized(publishLock) {
                current = block(current)
                current
            }
            trySend(PalmCameraUpdate.SessionChanged(next))
        }

        try {
            val cameraIds = manager.cameraIdList
            val irId = cameraIds.firstOrNull { it == IR_CAMERA_ID } ?: cameraIds.getOrNull(1)
            if (cameraIds.isEmpty()) {
                publish { it.copy(error = CameraError.NO_CAMERA) }
            } else if (irId == null) {
                publish { it.copy(error = CameraError.NO_IR) }
            } else {
                val setup = setupCamera(manager, irId)
                previewTexture.setDefaultBufferSize(setup.previewSize.width, setup.previewSize.height)
                val previewSurface = Surface(previewTexture)
                holder.previewSurface = previewSurface
                if (captureFrames) {
                    holder.reader = ImageReader.newInstance(
                        setup.analysisSize.width,
                        setup.analysisSize.height,
                        ImageFormat.YUV_420_888,
                        3,
                    ).apply {
                        setOnImageAvailableListener({ reader ->
                            if (closed.get()) return@setOnImageAvailableListener
                            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                            try {
                                PalmGrayConverter.compactY(image)?.let {
                                    trySend(PalmCameraUpdate.Frame(it))
                                }
                            } finally {
                                image.close()
                            }
                        }, handler)
                    }
                }
                publish {
                    it.copy(
                        previewWidth = setup.previewSize.width,
                        previewHeight = setup.previewSize.height,
                        sensorOrientation = setup.sensorOrientation,
                        lensFacing = setup.lensFacing,
                    )
                }
                openCamera(manager, irId, handler, closed, onOpened = { device ->
                    holder.device = device
                    val targets = buildList {
                        add(previewSurface)
                        holder.reader?.surface?.let(::add)
                    }
                    holder.targets = targets
                    holder.handler = handler
                    holder.closed = closed
                    holder.manualExposure = true
                    synchronized(exposureLock) {
                        active = ActiveCamera(holder, setup)
                    }
                    startSession(
                        camera = activeCamera(holder) ?: return@openCamera,
                        onReady = { publish { session -> session.copy(opened = true, error = null) } },
                        onFailed = {
                            publish { it.copy(opened = false, error = CameraError.IR_OPEN_FAILED) }
                        },
                    )
                }, onFailed = {
                    publish { it.copy(opened = false, error = CameraError.IR_OPEN_FAILED) }
                })
            }
        } catch (_: SecurityException) {
            publish { it.copy(error = CameraError.IR_OPEN_FAILED) }
        } catch (_: CameraAccessException) {
            publish { it.copy(error = CameraError.IR_OPEN_FAILED) }
        } catch (_: IllegalArgumentException) {
            publish { it.copy(error = CameraError.IR_OPEN_FAILED) }
        }

        awaitClose {
            closed.set(true)
            synchronized(exposureLock) {
                if (active?.holder === holder) active = null
            }
            holder.close()
            thread.quitSafely()
        }
    }.flowOn(Dispatchers.IO)

    fun adjustExposure(brighter: Boolean) {
        val camera = synchronized(exposureLock) { active } ?: return
        val handler = camera.holder.handler ?: return
        handler.post {
            if (camera.holder.closed?.get() == true) return@post
            if (camera.holder.device == null) return@post
            val now = System.currentTimeMillis()
            val changed = synchronized(exposureLock) {
                if (camera.holder.restarting) return@synchronized false
                if (now - camera.lastAdjustAt < ADJUST_INTERVAL_MS) return@synchronized false
                val moved = if (camera.holder.manualExposure) {
                    stepManual(camera, brighter)
                } else {
                    stepCompensation(camera, brighter)
                }
                if (moved) camera.lastAdjustAt = now
                moved
            }
            if (changed) applyLiveRequest(camera)
        }
    }

    fun restoreExposure() {
        val camera = synchronized(exposureLock) { active } ?: return
        val handler = camera.holder.handler ?: return
        handler.post {
            if (camera.holder.closed?.get() == true) return@post
            if (camera.holder.device == null) return@post
            val now = System.currentTimeMillis()
            val changed = synchronized(exposureLock) {
                if (camera.holder.restarting) return@synchronized false
                if (now - camera.lastAdjustAt < RESTORE_INTERVAL_MS) return@synchronized false
                val moved = if (camera.holder.manualExposure) {
                    stepTowardDefault(camera)
                } else {
                    stepCompensationTowardDefault(camera)
                }
                if (moved) camera.lastAdjustAt = now
                moved
            }
            if (changed) applyLiveRequest(camera)
        }
    }

    private fun activeCamera(holder: CameraHolder): ActiveCamera? {
        return synchronized(exposureLock) { active?.takeIf { it.holder === holder } }
    }

    private fun stepManual(camera: ActiveCamera, brighter: Boolean): Boolean {
        val nextExposure = camera.exposureNs + if (brighter) EXPOSURE_STEP_NS else -EXPOSURE_STEP_NS
        val clampedExposure = nextExposure.coerceIn(camera.minExposureNs, camera.maxExposureNs)
        if (clampedExposure != camera.exposureNs) {
            camera.exposureNs = clampedExposure
            return true
        }
        if (!brighter) return false
        val nextIso = (camera.iso + ISO_STEP).coerceIn(camera.minIso, camera.maxIso)
        if (nextIso == camera.iso) return false
        camera.iso = nextIso
        return true
    }

    private fun stepTowardDefault(camera: ActiveCamera): Boolean {
        if (camera.iso != camera.defaultIso) {
            camera.iso += if (camera.iso < camera.defaultIso) ISO_STEP else -ISO_STEP
            camera.iso = camera.iso.coerceIn(camera.minIso, camera.maxIso)
            if (camera.iso != camera.defaultIso &&
                kotlin.math.abs(camera.iso - camera.defaultIso) < ISO_STEP
            ) {
                camera.iso = camera.defaultIso
            }
            return true
        }
        if (camera.exposureNs == camera.defaultExposureNs) return false
        camera.exposureNs += if (camera.exposureNs < camera.defaultExposureNs) {
            EXPOSURE_STEP_NS
        } else {
            -EXPOSURE_STEP_NS
        }
        camera.exposureNs = camera.exposureNs.coerceIn(camera.minExposureNs, camera.maxExposureNs)
        if (kotlin.math.abs(camera.exposureNs - camera.defaultExposureNs) < EXPOSURE_STEP_NS) {
            camera.exposureNs = camera.defaultExposureNs
        }
        return true
    }

    private fun stepCompensation(camera: ActiveCamera, brighter: Boolean): Boolean {
        val next = camera.compensation + if (brighter) 1 else -1
        val clamped = next.coerceIn(camera.minCompensation, camera.maxCompensation)
        if (clamped == camera.compensation) return false
        camera.compensation = clamped
        return true
    }

    private fun stepCompensationTowardDefault(camera: ActiveCamera): Boolean {
        if (camera.compensation == 0) return false
        camera.compensation += if (camera.compensation < 0) 1 else -1
        return true
    }

    private fun applyLiveRequest(camera: ActiveCamera) {
        val session = camera.holder.session ?: return
        try {
            applyCurrentRequest(camera, session)
        } catch (_: Exception) {
            restartSession(camera)
        }
    }

    private fun restartSession(camera: ActiveCamera) {
        val holder = camera.holder
        if (holder.closed?.get() == true) return
        if (holder.restarting) return
        holder.restarting = true
        try {
            holder.session?.stopRepeating()
        } catch (_: Exception) {
        }
        holder.session?.close()
        holder.session = null
        startSession(
            camera = camera,
            onReady = { holder.restarting = false },
            onFailed = { holder.restarting = false },
        )
    }

    private data class CameraSetup(
        val previewSize: Size,
        val analysisSize: Size,
        val sensorOrientation: Int,
        val lensFacing: Int,
        val exposureNs: Long,
        val minExposureNs: Long,
        val maxExposureNs: Long,
        val iso: Int,
        val minIso: Int,
        val maxIso: Int,
        val minCompensation: Int,
        val maxCompensation: Int,
    )

    private class ActiveCamera(
        val holder: CameraHolder,
        setup: CameraSetup,
    ) {
        var exposureNs = setup.exposureNs
        val defaultExposureNs = setup.exposureNs
        val minExposureNs = setup.minExposureNs
        val maxExposureNs = setup.maxExposureNs
        var iso = setup.iso
        val defaultIso = setup.iso
        val minIso = setup.minIso
        val maxIso = setup.maxIso
        var compensation = 0
        val minCompensation = setup.minCompensation
        val maxCompensation = setup.maxCompensation
        var lastAdjustAt = 0L
    }

    private class CameraHolder {
        var device: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var previewSurface: Surface? = null
        var reader: ImageReader? = null
        var handler: Handler? = null
        var targets: List<Surface> = emptyList()
        var closed: AtomicBoolean? = null
        var manualExposure = true
        var restarting = false
        var manualVerifyLeft = MANUAL_VERIFY_FRAMES

        fun close() {
            try {
                session?.stopRepeating()
            } catch (_: Exception) {
            }
            session?.close()
            device?.close()
            reader?.close()
            previewSurface?.release()
        }
    }

    private fun setupCamera(manager: CameraManager, cameraId: String): CameraSetup {
        val characteristics = manager.getCameraCharacteristics(cameraId)
        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSize = map?.let { choosePreviewSize(it) } ?: Size(MAX_PREVIEW_WIDTH, MAX_PREVIEW_HEIGHT)
        val analysisSize = map?.let { chooseAnalysisSize(it) } ?: previewSize
        val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
            ?: CameraCharacteristics.LENS_FACING_BACK
        val exposureRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val isoRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val compensationRange = characteristics.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val hardwareMinExposure = exposureRange?.lower ?: FALLBACK_MIN_EXPOSURE_NS
        val hardwareMaxExposure = exposureRange?.upper ?: FALLBACK_MAX_EXPOSURE_NS
        val minExposure = maxOf(hardwareMinExposure, PALM_MIN_EXPOSURE_NS)
        val maxExposure = minOf(hardwareMaxExposure, PALM_MAX_EXPOSURE_NS).coerceAtLeast(minExposure)
        val hardwareMinIso = isoRange?.lower ?: FALLBACK_MIN_ISO
        val hardwareMaxIso = isoRange?.upper ?: FALLBACK_MAX_ISO
        val minIso = maxOf(hardwareMinIso, DEFAULT_ISO)
        val maxIso = minOf(hardwareMaxIso, PALM_MAX_ISO).coerceAtLeast(minIso)
        val minCompensation = maxOf(
            compensationRange?.lower ?: FALLBACK_MIN_COMPENSATION,
            PALM_MIN_COMPENSATION,
        )
        val maxCompensation = minOf(
            compensationRange?.upper ?: FALLBACK_MAX_COMPENSATION,
            PALM_MAX_COMPENSATION,
        ).coerceAtLeast(minCompensation)
        return CameraSetup(
            previewSize = previewSize,
            analysisSize = analysisSize,
            sensorOrientation = sensorOrientation,
            lensFacing = lensFacing,
            exposureNs = DEFAULT_EXPOSURE_NS.coerceIn(minExposure, maxExposure),
            minExposureNs = minExposure,
            maxExposureNs = maxExposure,
            iso = DEFAULT_ISO.coerceIn(minIso, maxIso),
            minIso = minIso,
            maxIso = maxIso,
            minCompensation = minCompensation,
            maxCompensation = maxCompensation,
        )
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(
        manager: CameraManager,
        cameraId: String,
        handler: Handler,
        closed: AtomicBoolean,
        onOpened: (CameraDevice) -> Unit,
        onFailed: () -> Unit,
    ) {
        var attempts = 0
        val callback = object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                if (closed.get()) {
                    camera.close()
                    return
                }
                onOpened(camera)
            }

            override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                if (!closed.get()) onFailed()
            }

            override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                if (closed.get()) return
                attempts += 1
                if (attempts < MAX_CAMERA_TRY) {
                    try {
                        manager.openCamera(cameraId, this, handler)
                    } catch (_: Exception) {
                        onFailed()
                    }
                } else {
                    onFailed()
                }
            }
        }
        try {
            manager.openCamera(cameraId, callback, handler)
        } catch (_: Exception) {
            onFailed()
        }
    }

    private fun startSession(
        camera: ActiveCamera,
        onReady: () -> Unit,
        onFailed: () -> Unit,
    ) {
        val device = camera.holder.device ?: return onFailed()
        val handler = camera.holder.handler ?: return onFailed()
        val closed = camera.holder.closed ?: return onFailed()
        val targets = camera.holder.targets
        try {
            device.createCaptureSession(targets, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (closed.get()) {
                        session.close()
                        return
                    }
                    try {
                        applyCurrentRequest(camera, session)
                        camera.holder.session = session
                        onReady()
                    } catch (_: Exception) {
                        session.close()
                        if (camera.holder.manualExposure) {
                            camera.holder.manualExposure = false
                            startSession(camera, onReady, onFailed)
                        } else {
                            onFailed()
                        }
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    session.close()
                    if (!closed.get()) onFailed()
                }
            }, handler)
        } catch (_: Exception) {
            onFailed()
        }
    }

    private fun applyCurrentRequest(
        camera: ActiveCamera,
        session: CameraCaptureSession,
    ) {
        val device = camera.holder.device ?: return
        val handler = camera.holder.handler ?: return
        applyRequest(
            device = device,
            session = session,
            targets = camera.holder.targets,
            handler = handler,
            manualExposure = camera.holder.manualExposure,
            exposureNs = camera.exposureNs,
            iso = camera.iso,
            compensation = camera.compensation,
        )
    }

    private fun applyRequest(
        device: CameraDevice,
        session: CameraCaptureSession,
        targets: List<Surface>,
        handler: Handler,
        manualExposure: Boolean,
        exposureNs: Long,
        iso: Int,
        compensation: Int,
    ) {
        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            targets.forEach { addTarget(it) }
            if (manualExposure) {
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_OFF)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs)
                set(CaptureRequest.SENSOR_SENSITIVITY, iso)
            } else {
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, compensation)
            }
            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
        }.build()
        val camera = synchronized(exposureLock) { active }
        session.setRepeatingRequest(
            request,
            object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    result: TotalCaptureResult,
                ) {
                    if (camera == null || !manualExposure) return
                    verifyManualResult(camera, result)
                }
            },
            handler,
        )
    }

    private fun verifyManualResult(camera: ActiveCamera, result: CaptureResult) {
        if (!camera.holder.manualExposure) return
        if (camera.holder.manualVerifyLeft <= 0) return
        camera.holder.manualVerifyLeft -= 1
        val aeMode = result.get(CaptureResult.CONTROL_AE_MODE)
        val applied = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
        val ignored = aeMode == CaptureResult.CONTROL_AE_MODE_ON ||
            (applied != null && kotlin.math.abs(applied - camera.exposureNs) > camera.exposureNs)
        if (!ignored) {
            camera.holder.manualVerifyLeft = 0
            return
        }
        if (camera.holder.manualVerifyLeft > 0) return
        camera.holder.manualExposure = false
        camera.holder.manualVerifyLeft = 0
        restartSession(camera)
    }

    private fun choosePreviewSize(map: android.hardware.camera2.params.StreamConfigurationMap): Size {
        val choices = map.getOutputSizes(SurfaceTexture::class.java) ?: return Size(640, 480)
        val withinLimit = choices.filter { it.width <= MAX_PREVIEW_WIDTH && it.height <= MAX_PREVIEW_HEIGHT }
        val matched = withinLimit.filter { it.height * MAX_PREVIEW_WIDTH == it.width * MAX_PREVIEW_HEIGHT }
        return matched.maxByOrNull { it.width.toLong() * it.height }
            ?: withinLimit.maxByOrNull { it.width.toLong() * it.height }
            ?: choices.first()
    }

    private fun chooseAnalysisSize(map: android.hardware.camera2.params.StreamConfigurationMap): Size {
        val choices = map.getOutputSizes(ImageFormat.YUV_420_888) ?: return Size(MAX_PREVIEW_WIDTH, MAX_PREVIEW_HEIGHT)
        val withinLimit = choices.filter { it.width <= MAX_PREVIEW_WIDTH && it.height <= MAX_PREVIEW_HEIGHT }
        return withinLimit.maxByOrNull { it.width.toLong() * it.height }
            ?: choices.minBy { it.width.toLong() * it.height }
    }

    private companion object {
        const val IR_CAMERA_ID = "1"
        const val MAX_PREVIEW_WIDTH = 1280
        const val MAX_PREVIEW_HEIGHT = 720
        const val MAX_CAMERA_TRY = 3
        const val DEFAULT_ISO = 100
        const val DEFAULT_EXPOSURE_NS = 5_000_000L
        const val EXPOSURE_STEP_NS = 1_000_000L
        const val ISO_STEP = 25
        const val PALM_MIN_EXPOSURE_NS = 2_000_000L//曝光合适值
        const val PALM_MAX_EXPOSURE_NS = 12_000_000L
        const val PALM_MAX_ISO = 200
        const val PALM_MIN_COMPENSATION = -2
        const val PALM_MAX_COMPENSATION = 2
        const val FALLBACK_MIN_EXPOSURE_NS = 1_000_000L
        const val FALLBACK_MAX_EXPOSURE_NS = 100_000_000L
        const val FALLBACK_MIN_ISO = 32
        const val FALLBACK_MAX_ISO = 2400
        const val FALLBACK_MIN_COMPENSATION = -6
        const val FALLBACK_MAX_COMPENSATION = 6
        const val ADJUST_INTERVAL_MS = 100L
        const val RESTORE_INTERVAL_MS = 200L
        const val MANUAL_VERIFY_FRAMES = 8
    }
}
