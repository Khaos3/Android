package com.example.detect_demo.ui.viewmodel

import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.detect_demo.data.model.CameraError
import com.example.detect_demo.data.model.PalmRegisterPreview
import com.example.detect_demo.data.repository.FingerprintRepository
import com.example.detect_demo.data.repository.PalmRegisterRepository
import com.example.detect_demo.data.repository.PersonRepository
import com.example.detect_demo.data.repository.WiegandRepository
import com.example.detect_demo.data.source.PalmSdkDataSource
import com.example.detect_demo.data.source.RegisterPhotoStore
import com.example.detect_demo.domain.CheckRegisterPhotoUseCase
import com.example.detect_demo.domain.RegisterPersonUseCase
import com.example.detect_demo.ui.state.RegisterEvent
import com.example.detect_demo.ui.state.RegisterUiState
import java.io.File
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegisterViewModel(
    private val photos: RegisterPhotoStore,
    private val checkPhoto: CheckRegisterPhotoUseCase,
    private val registerPerson: RegisterPersonUseCase,
    private val palmRegister: PalmRegisterRepository,
    private val palmSdk: PalmSdkDataSource,
    private val fingerprints: FingerprintRepository,
    private val wiegand: WiegandRepository,
    private val people: PersonRepository,
) : ViewModel() {
    private val form = MutableStateFlow(RegisterUiState())
    private val permissionGranted = MutableStateFlow<Boolean?>(null)
    private val previewSurface = MutableStateFlow<SurfaceTexture?>(null)
    private val displayRotation = MutableStateFlow(Surface.ROTATION_0)
    private val palmEnrolling = MutableStateFlow(false)
    private val eventsFlow = MutableSharedFlow<RegisterEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<RegisterEvent> = eventsFlow.asSharedFlow()
    private var latestCapture: String? = null
    private var ignorePreviewSuccess = false
    private var enrollRequested = false
    private var fingerprintJob: Job? = null
    private var cardJob: Job? = null

    private val previewState: StateFlow<PalmRegisterPreview?> = combine(
        permissionGranted,
        previewSurface,
        form,
    ) { granted, surface, current ->
        Triple(granted, surface, current.palmEnrollOpen)
    }.distinctUntilChanged().flatMapLatest { (granted, surface, open) ->
        if (!open) flowOf(null) else openPalmCamera(granted, surface)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val uiState: StateFlow<RegisterUiState> = combine(
        form,
        previewState,
        permissionGranted,
        palmEnrolling,
    ) { current, preview, granted, enrolling ->
        toUiState(current, preview, granted, enrolling)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RegisterUiState(palmMessage = "请将手掌放在识别区域"),
    )

    init {
        viewModelScope.launch {
            previewState.collect { preview ->
                if (preview == null) return@collect
                if (ignorePreviewSuccess && !preview.success) ignorePreviewSuccess = false
                if (preview.success && !ignorePreviewSuccess) {
                    form.update { it.copy(palmCaptured = true, palmError = null) }
                }
                if (preview.finished) palmEnrolling.value = false
                maybeStartEnrollment(preview)
            }
        }
    }

    fun onScreenStarted() {
        if (cardJob?.isActive == true) return
        cardJob = viewModelScope.launch {
            wiegand.observe()
                .catch { error ->
                    form.update { it.copy(cardError = error.message ?: "读卡失败") }
                }
                .collect { card ->
                    if (form.value.isSaving) return@collect
                    val taken = people.findByCard(card.decimal)
                    if (taken != null) {
                        form.update { it.copy(cardError = "此卡已登记") }
                        return@collect
                    }
                    form.update {
                        it.copy(
                            cardCaptured = true,
                            cardNumber = card.decimal,
                            cardError = null,
                        )
                    }
                }
        }
    }

    fun onScreenStopped() {
        cardJob?.cancel()
        cardJob = null
    }

    fun onCameraPermissionResult(granted: Boolean) {
        permissionGranted.value = granted
    }

    fun onPreviewSurfaceReady(surface: SurfaceTexture?) {
        previewSurface.value = surface
    }

    fun onDisplayRotation(rotation: Int) {
        displayRotation.value = rotation
    }

    fun onPhotoClicked() {
        if (busy()) return
        eventsFlow.tryEmit(RegisterEvent.CapturePhoto)
    }

    fun captureFile(): File {
        val file = photos.createFile()
        latestCapture = file.absolutePath
        return file
    }

    fun onCameraDenied() {
        form.update { it.copy(errorMessage = "需要相机权限") }
    }

    fun onCameraUnavailable() {
        form.update { it.copy(errorMessage = "未找到相机") }
    }

    fun onPhotoCaptured(path: String, saved: Boolean) {
        viewModelScope.launch {
            if (!saved) {
                if (path != form.value.photoPath) withContext(Dispatchers.IO) { photos.delete(path) }
                return@launch
            }
            val ready = withContext(Dispatchers.IO) { photos.normalize(path) }
            if (path != latestCapture) {
                withContext(Dispatchers.IO) { photos.delete(path) }
                return@launch
            }
            if (ready == null) {
                withContext(Dispatchers.IO) { photos.delete(path) }
                form.update { it.copy(errorMessage = "照片无效") }
                return@launch
            }
            val previous = form.value.photoPath
            if (previous != null && previous != ready) {
                withContext(Dispatchers.IO) { photos.delete(previous) }
            }
            form.update { it.copy(photoPath = ready, errorMessage = "正在检测照片") }
            val issue = checkPhoto(ready)
            if (ready != latestCapture) return@launch
            form.update { current ->
                if (current.photoPath != ready) current else current.copy(errorMessage = issue)
            }
        }
    }

    fun onPalmEnrollClicked() {
        if (busy()) return
        if (permissionGranted.value != true) {
            form.update { it.copy(errorMessage = "需要相机权限") }
            return
        }
        viewModelScope.launch {
            val status = palmSdk.ensureReady()
            if (!status.ready && status.needsAuth) {
                form.update {
                    it.copy(
                        palmAuthOpen = true,
                        palmAuthMessage = status.message,
                        palmAuthBusy = false,
                        palmError = null,
                        errorMessage = null,
                    )
                }
                return@launch
            }
            openPalmEnroll()
        }
    }

    fun onPalmAuthConfirm(code: String) {
        if (form.value.palmAuthBusy) return
        val authCode = code.trim()
        if (authCode.isEmpty()) {
            form.update { it.copy(palmAuthMessage = "请输入授权码") }
            return
        }
        viewModelScope.launch {
            form.update { it.copy(palmAuthBusy = true, palmAuthMessage = "正在授权") }
            val status = palmSdk.initialize(authCode)
            if (status.ready) {
                form.update {
                    it.copy(palmAuthOpen = false, palmAuthMessage = "", palmAuthBusy = false)
                }
                openPalmEnroll()
            } else {
                form.update {
                    it.copy(
                        palmAuthOpen = true,
                        palmAuthBusy = false,
                        palmAuthMessage = status.message.ifBlank { "授权失败，请重试" },
                    )
                }
            }
        }
    }

    fun onPalmAuthCancel() {
        if (form.value.palmAuthBusy) return
        form.update { it.copy(palmAuthOpen = false, palmAuthMessage = "", palmAuthBusy = false) }
    }

    private fun openPalmEnroll() {
        enrollRequested = true
        ignorePreviewSuccess = form.value.palmCaptured
        palmRegister.discardCapture()
        form.update {
            it.copy(
                palmEnrollOpen = true,
                palmCaptured = false,
                palmError = null,
                errorMessage = null,
            )
        }
    }

    fun onPalmEnrollConfirmed() {
        if (!form.value.palmCaptured) return
        palmRegister.retainCapture()
        enrollRequested = false
        palmEnrolling.value = false
        form.update { it.copy(palmEnrollOpen = false, palmError = null) }
    }

    fun onPalmEnrollCancelled() {
        enrollRequested = false
        ignorePreviewSuccess = true
        palmEnrolling.value = false
        palmRegister.discardCapture()
        viewModelScope.launch { palmRegister.stopEnrollment() }
        form.update {
            it.copy(
                palmEnrollOpen = false,
                palmCaptured = false,
                palmError = null,
            )
        }
    }

    fun onFingerprintEnrollClicked() {
        if (busy()) return
        val previous = if (form.value.fingerprintCaptured) form.value.fingerprintIndex else 0
        fingerprintJob?.cancel()
        form.update {
            it.copy(
                fingerprintEnrollOpen = true,
                fingerprintEnrolling = true,
                fingerprintCaptured = false,
                fingerprintIndex = 0,
                fingerprintMessage = "正在准备指纹设备",
            )
        }
        fingerprintJob = viewModelScope.launch {
            if (previous > 0) fingerprints.remove(previous)
            fingerprints.enroll().collect { progress ->
                form.update {
                    it.copy(
                        fingerprintEnrolling = !progress.finished,
                        fingerprintCaptured = progress.success,
                        fingerprintIndex = if (progress.success) progress.index else it.fingerprintIndex,
                        fingerprintMessage = progress.message,
                    )
                }
            }
        }
    }

    fun onFingerprintEnrollConfirmed() {
        if (!form.value.fingerprintCaptured) return
        fingerprintJob?.cancel()
        form.update {
            it.copy(
                fingerprintEnrollOpen = false,
                fingerprintEnrolling = false,
                fingerprintMessage = null,
            )
        }
    }

    fun onFingerprintEnrollCancelled() {
        val index = form.value.fingerprintIndex
        fingerprintJob?.cancel()
        form.update {
            it.copy(
                fingerprintEnrollOpen = false,
                fingerprintEnrolling = false,
                fingerprintCaptured = false,
                fingerprintIndex = 0,
                fingerprintMessage = null,
            )
        }
        if (index > 0) {
            viewModelScope.launch { fingerprints.remove(index) }
        }
    }

    fun onConfirm(name: String, number: String) {
        if (busy()) return
        val photoPath = form.value.photoPath.orEmpty()
        val palmCaptured = form.value.palmCaptured
        viewModelScope.launch {
            form.update { it.copy(isSaving = true, errorMessage = null, palmError = null) }
            val fingerIndex = if (form.value.fingerprintCaptured) form.value.fingerprintIndex else 0
            val cardNumber = if (form.value.cardCaptured) form.value.cardNumber else ""
            val failure = registerPerson(name, number, photoPath, palmCaptured, fingerIndex, cardNumber)
            if (failure == null) {
                eventsFlow.tryEmit(RegisterEvent.Saved)
            } else {
                if (failure.recapturePalm) {
                    ignorePreviewSuccess = true
                    palmRegister.discardCapture()
                    launch { palmRegister.stopEnrollment() }
                }
                form.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = if (failure.palm) null else failure.message,
                        palmError = if (failure.palm) failure.message else null,
                        palmCaptured = if (failure.recapturePalm) false else it.palmCaptured,
                    )
                }
            }
        }
    }

    private fun busy(): Boolean {
        val current = form.value
        return current.isSaving || current.palmEnrollOpen || current.fingerprintEnrollOpen || current.palmAuthOpen
    }

    private fun maybeStartEnrollment(preview: PalmRegisterPreview) {
        if (!enrollRequested || palmEnrolling.value || form.value.palmCaptured) return
        if (!preview.session.opened || !preview.sdkReady) return
        enrollRequested = false
        viewModelScope.launch {
            val result = palmRegister.startEnrollment()
            if (result.finished) {
                form.update {
                    it.copy(
                        palmError = if (result.success) null else result.message,
                        palmCaptured = result.success,
                    )
                }
                palmEnrolling.value = false
            } else {
                form.update { it.copy(palmError = null) }
                palmEnrolling.value = true
            }
        }
    }

    private fun openPalmCamera(granted: Boolean?, surface: SurfaceTexture?): Flow<PalmRegisterPreview?> {
        return when {
            granted == null || surface == null -> flowOf(null)
            !granted -> flowOf(null)
            else -> palmRegister.observe(surface, displayRotation)
                .map<PalmRegisterPreview, PalmRegisterPreview?> { it }
                .onStart { emit(null) }
                .catch { emit(PalmRegisterPreview(message = "打开红外相机失败")) }
        }
    }

    private fun toUiState(
        current: RegisterUiState,
        preview: PalmRegisterPreview?,
        granted: Boolean?,
        enrolling: Boolean,
    ): RegisterUiState {
        val cameraMessage = when {
            !current.palmEnrollOpen -> null
            granted == false -> "需要相机权限"
            preview == null -> "正在打开红外相机"
            preview.session.error == CameraError.NO_CAMERA -> "未找到相机"
            preview.session.error == CameraError.NO_IR -> "未找到红外相机"
            preview.session.error == CameraError.IR_OPEN_FAILED ||
                preview.session.error == CameraError.RGB_OPEN_FAILED -> "红外相机打开失败"
            preview.message == "打开红外相机失败" -> preview.message
            else -> null
        }
        val palmCaptured = current.palmCaptured || (preview?.success == true && !ignorePreviewSuccess)
        val palmMessage = when {
            current.palmEnrollOpen && cameraMessage != null -> cameraMessage
            current.palmEnrollOpen && (enrolling || preview?.enrolling == true) -> preview?.message
            current.palmEnrollOpen && !current.palmError.isNullOrBlank() -> current.palmError
            current.palmEnrollOpen && palmCaptured -> "掌静脉提取成功，请确认或取消"
            current.palmEnrollOpen && !preview?.message.isNullOrBlank() -> preview?.message
            current.palmEnrollOpen -> "请将手掌放在识别区域"
            current.isSaving && palmCaptured -> "正在保存掌静脉"
            !current.palmError.isNullOrBlank() -> current.palmError
            palmCaptured -> "已采集，确认后一起保存"
            else -> "请将手掌放在识别区域"
        }
        return current.copy(
            palmEnrolling = enrolling || preview?.enrolling == true,
            palmCaptured = palmCaptured,
            palmMessage = palmMessage,
            previewWidth = preview?.session?.previewWidth ?: 0,
            previewHeight = preview?.session?.previewHeight ?: 0,
            sensorOrientation = preview?.session?.sensorOrientation ?: 0,
            lensFacing = preview?.session?.lensFacing ?: 0,
        )
    }
}
