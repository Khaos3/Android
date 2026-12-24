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
import java.util.concurrent.atomic.AtomicBoolean
import com.FaceVerifyAP1.data.model.CameraError
import com.FaceVerifyAP1.data.model.CameraSession
import com.FaceVerifyAP1.data.model.CameraUpdate
import com.FaceVerifyAP1.data.model.YuvFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlin.math.min

class CameraLocalDataSource(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val exposureLock = Any()
    private var activeIr: ActiveIr? = null

    @SuppressLint("MissingPermission")
    fun observe(previewTexture: SurfaceTexture): Flow<CameraUpdate> = callbackFlow {
        val manager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val thread = HandlerThread("CameraBackground").apply { start() }
        val handler = Handler(thread.looper)
        val holder = CameraHolder()
        val closed = AtomicBoolean(false)
        val publishLock = Any()
        holder.handler = handler
        holder.closed = closed
        var current = CameraSession()

        val rgbFrames = Channel<YuvFrame>(Channel.CONFLATED)
        val irFrames = Channel<YuvFrame>(Channel.CONFLATED)
        val rgbJob = launch {
            for (frame in rgbFrames) {
                send(CameraUpdate.RgbFrame(frame))
            }
        }
        val irJob = launch {
            for (frame in irFrames) {
                send(CameraUpdate.IrFrame(frame))
            }
        }

        fun publish(block: (CameraSession) -> CameraSession) {
            val next = synchronized(publishLock) {
                current = block(current)
                current
            }
            trySend(CameraUpdate.SessionChanged(next))
        }

        try {
            val cameraIds = manager.cameraIdList
            if (cameraIds.isEmpty()) {
                publish { it.copy(error = CameraError.NO_CAMERA) }
            } else {
                val rgbId = cameraIds[0]
                val irId = cameraIds.getOrNull(1)
                val rgbSetup = setupCamera(manager, rgbId)
                val irSetup = irId?.let { id ->
                    runCatching { setupCamera(manager, id, palmAnalysis = true) }.getOrNull()
                }
                previewTexture.setDefaultBufferSize(rgbSetup.previewSize.width, rgbSetup.previewSize.height)
                val previewSurface = Surface(previewTexture)
                holder.previewSurface = previewSurface
                holder.rgbReader = newReader(rgbSetup.analysisSize, handler) { image ->
                    copyYuv(image)?.let(rgbFrames::trySend)
                }
                publish {
                    it.copy(
                        previewWidth = rgbSetup.previewSize.width,
                        previewHeight = rgbSetup.previewSize.height,
                        sensorOrientation = rgbSetup.sensorOrientation,
                        lensFacing = rgbSetup.lensFacing,
                        irSensorOrientation = irSetup?.sensorOrientation ?: 0,
                        irLensFacing = irSetup?.lensFacing ?: 0,
                        error = when {
                            irId == null -> CameraError.NO_IR
                            irSetup == null -> CameraError.IR_OPEN_FAILED
                            else -> null
                        },
                    )
                }
                openCamera(manager, rgbId, handler, closed, onOpened = { device ->
                    holder.rgbDevice = device
                    val reader = holder.rgbReader
                    if (reader == null) {
                        device.close()
                    } else {
                        startSession(
                            device = device,
                            targets = listOf(previewSurface, reader.surface),
                            handler = handler,
                            closed = closed,
                            onSession = { holder.rgbSession = it },
                            onReady = { publish { it.copy(rgbOpened = true) } },
                            onFailed = {
                                publish { it.copy(rgbOpened = false, error = CameraError.RGB_OPEN_FAILED) }
                            },
                        )
                    }
                }, onFailed = {
                    publish { it.copy(rgbOpened = false, error = CameraError.RGB_OPEN_FAILED) }
                })
                if (irId != null && irSetup != null) {
                    holder.irReader = newReader(irSetup.analysisSize, handler) { image ->
                        copyYuv(image)?.let(irFrames::trySend)
                    }
                    val irReader = holder.irReader
                    if (irReader == null) {
                        publish { it.copy(error = CameraError.IR_OPEN_FAILED) }
                    } else {
                        openCamera(manager, irId, handler, closed, onOpened = { device ->
                            holder.irDevice = device
                            holder.irTargets = listOf(irReader.surface)
                            holder.irManualExposure = true
                            holder.irManualVerifyLeft = MANUAL_VERIFY_FRAMES
                            synchronized(exposureLock) {
                                activeIr = ActiveIr(holder, irSetup)
                            }
                            startIrSession(
                                onReady = { publish { session -> session.copy(irOpened = true) } },
                                onFailed = {
                                    publish { it.copy(irOpened = false, error = CameraError.IR_OPEN_FAILED) }
                                },
                            )
                        }, onFailed = {
                            publish { it.copy(irOpened = false, error = CameraError.IR_OPEN_FAILED) }
                        })
                    }
                }
            }
        } catch (_: SecurityException) {
            publish { it.copy(error = CameraError.RGB_OPEN_FAILED) }
        } catch (_: CameraAccessException) {
            publish { it.copy(error = CameraError.RGB_OPEN_FAILED) }
        } catch (_: IllegalArgumentException) {
            publish { it.copy(error = CameraError.RGB_OPEN_FAILED) }
        }

        awaitClose {
            closed.set(true)
            rgbFrames.close()
            irFrames.close()
            rgbJob.cancel()
            irJob.cancel()
            synchronized(exposureLock) {
                if (activeIr?.holder === holder) activeIr = null
            }
            holder.close()
            thread.quitSafely()
        }
    }.flowOn(Dispatchers.IO)

    fun adjustExposure(brighter: Boolean) {
        val camera = synchronized(exposureLock) { activeIr } ?: return
        val handler = camera.holder.handler ?: return
        handler.post {
            if (camera.holder.closed?.get() == true) return@post
            if (camera.holder.irDevice == null) return@post
            val now = System.currentTimeMillis()
            val changed = synchronized(exposureLock) {
                if (camera.holder.irRestarting) return@synchronized false
                if (now - camera.lastAdjustAt < ADJUST_INTERVAL_MS) return@synchronized false
                val moved = if (camera.holder.irManualExposure) {
                    stepManual(camera, brighter)
                } else {
                    stepCompensation(camera, brighter)
                }
                if (moved) camera.lastAdjustAt = now
                moved
            }
            if (changed) applyLiveIrRequest(camera)
        }
    }

    fun restoreExposure() {
        val camera = synchronized(exposureLock) { activeIr } ?: return
        val handler = camera.holder.handler ?: return
        handler.post {
            if (camera.holder.closed?.get() == true) return@post
            if (camera.holder.irDevice == null) return@post
            val now = System.currentTimeMillis()
            val changed = synchronized(exposureLock) {
                if (camera.holder.irRestarting) return@synchronized false
                if (now - camera.lastAdjustAt < RESTORE_INTERVAL_MS) return@synchronized false
                val moved = if (camera.holder.irManualExposure) {
                    stepTowardDefault(camera)
                } else {
                    stepCompensationTowardDefault(camera)
                }
                if (moved) camera.lastAdjustAt = now
                moved
            }
            if (changed) applyLiveIrRequest(camera)
        }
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

    private class ActiveIr(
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
        var rgbDevice: CameraDevice? = null
        var irDevice: CameraDevice? = null
        var rgbSession: CameraCaptureSession? = null
        var irSession: CameraCaptureSession? = null
        var rgbReader: ImageReader? = null
        var irReader: ImageReader? = null
        var previewSurface: Surface? = null
        var handler: Handler? = null
        var closed: AtomicBoolean? = null
        var irTargets: List<Surface> = emptyList()
        var irManualExposure = true
        var irRestarting = false
        var irManualVerifyLeft = MANUAL_VERIFY_FRAMES

        fun close() {
            listOf(rgbSession, irSession).forEach { session ->
                try {
                    session?.stopRepeating()
                } catch (_: Exception) {
                }
                session?.close()
            }
            rgbDevice?.close()
            irDevice?.close()
            rgbReader?.close()
            irReader?.close()
            previewSurface?.release()
        }
    }

    private fun setupCamera(
        manager: CameraManager,
        cameraId: String,
        palmAnalysis: Boolean = false,
    ): CameraSetup {
        val characteristics = manager.getCameraCharacteristics(cameraId)
        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSize = map?.let { choosePreviewSize(it) } ?: Size(MAX_PREVIEW_WIDTH, MAX_PREVIEW_HEIGHT)
        val analysisSize = map?.let {
            if (palmAnalysis) choosePalmAnalysisSize(it) else chooseAnalysisSize(it)
        } ?: Size(MAX_DATA_WIDTH, MAX_DATA_HEIGHT)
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

    private fun newReader(size: Size, handler: Handler, onFrame: (Image) -> Unit): ImageReader {
        return ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2).apply {
            setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    onFrame(image)
                } finally {
                    image.close()
                }
            }, handler)
        }
    }

    private fun copyYuv(image: Image): YuvFrame? {
        if (image.format != ImageFormat.YUV_420_888) return null
        val width = image.width
        val height = image.height
        val planes = image.planes
        val ySize = width * height
        val out = ByteArray(ySize + ySize / 2)
        if (planes.size == 1) {
            val buffer = planes[0].buffer
            buffer.get(out, 0, min(buffer.remaining(), out.size))
            return YuvFrame(out, width, height, format = 2)
        }
        if (planes.size != 3) return null
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer
        if (!copyYPlane(planes[0], width, height, out)) return null
        if (planes[1].pixelStride == 1) {
            val quarter = ySize / 4
            uBuffer.get(out, ySize, min(uBuffer.remaining(), quarter))
            vBuffer.get(out, ySize + quarter, min(vBuffer.remaining(), quarter))
            return YuvFrame(out, width, height, format = 0)
        }
        vBuffer.get(out, ySize, min(vBuffer.remaining(), ySize / 2))
        return YuvFrame(out, width, height, format = 2)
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
        device: CameraDevice,
        targets: List<Surface>,
        handler: Handler,
        closed: AtomicBoolean,
        onSession: (CameraCaptureSession) -> Unit,
        onReady: () -> Unit,
        onFailed: () -> Unit,
    ) {
        try {
            device.createCaptureSession(targets, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (closed.get()) {
                        session.close()
                        return
                    }
                    try {
                        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            targets.forEach { addTarget(it) }
                            set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                            set(
                                CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE,
                            )
                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                        }.build()
                        session.setRepeatingRequest(request, null, handler)
                        onSession(session)
                        onReady()
                    } catch (_: Exception) {
                        session.close()
                        onFailed()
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

    private fun startIrSession(
        onReady: () -> Unit,
        onFailed: () -> Unit,
    ) {
        val camera = synchronized(exposureLock) { activeIr } ?: return onFailed()
        val device = camera.holder.irDevice ?: return onFailed()
        val handler = camera.holder.handler ?: return onFailed()
        val closed = camera.holder.closed ?: return onFailed()
        val targets = camera.holder.irTargets
        try {
            device.createCaptureSession(targets, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (closed.get()) {
                        session.close()
                        return
                    }
                    try {
                        applyCurrentIrRequest(camera, session)
                        camera.holder.irSession = session
                        onReady()
                    } catch (_: Exception) {
                        session.close()
                        if (camera.holder.irManualExposure) {
                            camera.holder.irManualExposure = false
                            startIrSession(onReady, onFailed)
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

    private fun applyCurrentIrRequest(
        camera: ActiveIr,
        session: CameraCaptureSession,
    ) {
        val device = camera.holder.irDevice ?: return
        val handler = camera.holder.handler ?: return
        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            camera.holder.irTargets.forEach { addTarget(it) }
            if (camera.holder.irManualExposure) {
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_OFF)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.SENSOR_EXPOSURE_TIME, camera.exposureNs)
                set(CaptureRequest.SENSOR_SENSITIVITY, camera.iso)
            } else {
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, camera.compensation)
            }
            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
        }.build()
        session.setRepeatingRequest(
            request,
            object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    result: TotalCaptureResult,
                ) {
                    if (!camera.holder.irManualExposure) return
                    verifyManualResult(camera, result)
                }
            },
            handler,
        )
    }

    private fun verifyManualResult(camera: ActiveIr, result: CaptureResult) {
        if (!camera.holder.irManualExposure) return
        if (camera.holder.irManualVerifyLeft <= 0) return
        camera.holder.irManualVerifyLeft -= 1
        val aeMode = result.get(CaptureResult.CONTROL_AE_MODE)
        val applied = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
        val ignored = aeMode == CaptureResult.CONTROL_AE_MODE_ON ||
            (applied != null && kotlin.math.abs(applied - camera.exposureNs) > camera.exposureNs)
        if (!ignored) {
            camera.holder.irManualVerifyLeft = 0
            return
        }
        if (camera.holder.irManualVerifyLeft > 0) return
        camera.holder.irManualExposure = false
        camera.holder.irManualVerifyLeft = 0
        restartIrSession(camera)
    }

    private fun stepManual(camera: ActiveIr, brighter: Boolean): Boolean {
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

    private fun stepTowardDefault(camera: ActiveIr): Boolean {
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

    private fun stepCompensation(camera: ActiveIr, brighter: Boolean): Boolean {
        val next = camera.compensation + if (brighter) 1 else -1
        val clamped = next.coerceIn(camera.minCompensation, camera.maxCompensation)
        if (clamped == camera.compensation) return false
        camera.compensation = clamped
        return true
    }

    private fun stepCompensationTowardDefault(camera: ActiveIr): Boolean {
        if (camera.compensation == 0) return false
        camera.compensation += if (camera.compensation < 0) 1 else -1
        return true
    }

    private fun applyLiveIrRequest(camera: ActiveIr) {
        val session = camera.holder.irSession ?: return
        try {
            applyCurrentIrRequest(camera, session)
        } catch (_: Exception) {
            restartIrSession(camera)
        }
    }

    private fun restartIrSession(camera: ActiveIr) {
        val holder = camera.holder
        if (holder.closed?.get() == true) return
        if (holder.irRestarting) return
        holder.irRestarting = true
        try {
            holder.irSession?.stopRepeating()
        } catch (_: Exception) {
        }
        holder.irSession?.close()
        holder.irSession = null
        startIrSession(
            onReady = { holder.irRestarting = false },
            onFailed = { holder.irRestarting = false },
        )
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
        val choices = map.getOutputSizes(ImageFormat.YUV_420_888) ?: return Size(MAX_DATA_WIDTH, MAX_DATA_HEIGHT)
        val matched = choices.firstOrNull {
            (it.width == MAX_DATA_WIDTH && it.height == MAX_DATA_HEIGHT) ||
                (it.width == MAX_DATA_HEIGHT && it.height == MAX_DATA_WIDTH)
        }
        if (matched != null) return matched
        val target = MAX_DATA_WIDTH.toLong() * MAX_DATA_HEIGHT
        return choices.minBy { size ->
            kotlin.math.abs(size.width.toLong() * size.height - target)
        }
    }

    private fun choosePalmAnalysisSize(map: android.hardware.camera2.params.StreamConfigurationMap): Size {
        val choices = map.getOutputSizes(ImageFormat.YUV_420_888) ?: return Size(MAX_PREVIEW_WIDTH, MAX_PREVIEW_HEIGHT)
        val withinLimit = choices.filter { it.width <= MAX_IR_PALM_WIDTH && it.height <= MAX_IR_PALM_HEIGHT }
        return withinLimit.maxByOrNull { it.width.toLong() * it.height }
            ?: choices.minBy { it.width.toLong() * it.height }
    }

    private fun copyYPlane(plane: Image.Plane, width: Int, height: Int, out: ByteArray): Boolean {
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val source = plane.buffer.duplicate()
        if (pixelStride == 1 && rowStride == width) {
            val size = width * height
            if (source.remaining() < size) return false
            source.get(out, 0, size)
            return true
        }
        val row = ByteArray((width - 1) * pixelStride + 1)
        val base = source.position()
        for (r in 0 until height) {
            val offset = base + r * rowStride
            if (offset < 0 || offset + row.size > source.limit()) return false
            source.position(offset)
            source.get(row, 0, row.size)
            val dest = r * width
            for (c in 0 until width) {
                out[dest + c] = row[c * pixelStride]
            }
        }
        return true
    }

    private companion object {
        const val MAX_PREVIEW_WIDTH = 1920
        const val MAX_PREVIEW_HEIGHT = 1080
        const val MAX_DATA_WIDTH = 640
        const val MAX_DATA_HEIGHT = 480
        const val MAX_IR_PALM_WIDTH = 1280
        const val MAX_IR_PALM_HEIGHT = 720
        const val MAX_CAMERA_TRY = 3
        const val DEFAULT_ISO = 100
        const val DEFAULT_EXPOSURE_NS = 5_000_000L
        const val EXPOSURE_STEP_NS = 1_000_000L
        const val ISO_STEP = 25
        const val PALM_MIN_EXPOSURE_NS = 2_000_000L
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
