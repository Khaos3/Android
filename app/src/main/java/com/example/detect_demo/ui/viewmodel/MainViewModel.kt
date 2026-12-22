package com.example.detect_demo.ui.viewmodel

import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.detect_demo.data.model.CameraError
import com.example.detect_demo.data.model.DetectedFace
import com.example.detect_demo.data.model.LiveResult
import com.example.detect_demo.data.model.CardMatch
import com.example.detect_demo.data.model.FingerprintMatch
import com.example.detect_demo.data.model.RecognizePreview
import com.example.detect_demo.data.repository.FingerprintRepository
import com.example.detect_demo.data.repository.RecognizeRepository
import com.example.detect_demo.data.repository.WiegandRepository
import com.example.detect_demo.data.source.PalmSdkDataSource
import com.example.detect_demo.ui.state.FaceRect
import com.example.detect_demo.ui.state.MainEvent
import com.example.detect_demo.ui.state.MainUiState
import com.example.detect_demo.ui.state.RecognitionPhase
import com.example.detect_demo.ui.utils.FaceBoxStabilizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: RecognizeRepository,
    private val fingerprints: FingerprintRepository,
    private val wiegand: WiegandRepository,
    private val palmSdk: PalmSdkDataSource,
) : ViewModel() {
    private val permissionGranted = MutableStateFlow<Boolean?>(null)
    private val previewSurface = MutableStateFlow<SurfaceTexture?>(null)
    private val displayRotation = MutableStateFlow(Surface.ROTATION_0)
    private val palmEpoch = MutableStateFlow(0)
    private val palmAuth = MutableStateFlow(PalmAuthState())
    private val cardMatch = MutableStateFlow(CardMatch())
    private var cardJob: Job? = null
    private var cardHoldJob: Job? = null
    private val eventsFlow = MutableSharedFlow<MainEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<MainEvent> = eventsFlow.asSharedFlow()

    private val cameraState: StateFlow<MainUiState> = combine(
        permissionGranted,
        previewSurface,
        palmEpoch,
    ) { granted, surface, _ ->
        granted to surface
    }.flatMapLatest { (granted, surface) ->
        openCameras(granted, surface)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = openingState(),
    )

    val uiState: StateFlow<MainUiState> = combine(cameraState, palmAuth, cardMatch) { state, auth, card ->
        state.copy(
            palmAuthOpen = auth.open,
            palmAuthMessage = auth.message,
            palmAuthBusy = auth.busy,
        ).withCard(card)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = openingState(),
    )

    init {
        viewModelScope.launch {
            val status = palmSdk.ensureReady()
            if (!status.ready && status.needsAuth) {
                palmAuth.value = PalmAuthState(open = true, message = status.message)
            }
        }
    }

    fun onScreenStarted() {
        if (cardJob?.isActive == true) return
        cardMatch.value = CardMatch()
        cardJob = viewModelScope.launch {
            wiegand.identify()
                .catch { cardMatch.value = CardMatch() }
                .collect { match -> showCard(match) }
        }
    }

    fun onScreenStopped() {
        cardJob?.cancel()
        cardJob = null
        cardHoldJob?.cancel()
        cardHoldJob = null
        cardMatch.value = CardMatch()
    }

    private fun showCard(match: CardMatch) {
        cardMatch.value = match
        cardHoldJob?.cancel()
        cardHoldJob = viewModelScope.launch {
            delay(CARD_HOLD_MS)
            cardMatch.value = CardMatch()
        }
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

    fun onSettingsClicked() {
        eventsFlow.tryEmit(MainEvent.OpenMenu)
    }

    fun onRegisterClicked() {
        eventsFlow.tryEmit(MainEvent.OpenRegister)
    }

    fun onPalmAuthConfirm(code: String) {
        if (palmAuth.value.busy) return
        val authCode = code.trim()
        if (authCode.isEmpty()) {
            palmAuth.update { it.copy(message = "请输入授权码") }
            return
        }
        viewModelScope.launch {
            palmAuth.update { it.copy(busy = true, message = "正在授权") }
            val status = palmSdk.initialize(authCode)
            if (status.ready) {
                palmAuth.value = PalmAuthState()
                palmEpoch.update { it + 1 }
            } else {
                palmAuth.value = PalmAuthState(
                    open = true,
                    message = status.message.ifBlank { "授权失败，请重试" },
                )
            }
        }
    }

    fun onPalmAuthCancel() {
        if (palmAuth.value.busy) return
        palmAuth.value = PalmAuthState()
    }

    private fun openCameras(granted: Boolean?, surface: SurfaceTexture?): Flow<MainUiState> {
        return when {
            granted == null -> flowOf(openingState())
            !granted -> flowOf(
                MainUiState(
                    phase = RecognitionPhase.FAILED,
                    title = "需要相机权限",
                    subtitle = "请允许后重试",
                    errorMessage = "需要相机权限",
                ),
            )
            surface == null -> flowOf(openingState())
            else -> {
                val stabilizer = FaceBoxStabilizer()
                val recognition = RecognitionFlow()
                var liveResult: LiveResult? = null
                val camera = repository.observe(surface, displayRotation)
                    .map { preview ->
                        val facePreview = preview.face
                        if (facePreview.frameChecked) liveResult = facePreview.live
                        val face = if (facePreview.frameChecked) {
                            stabilizer.onFrame(facePreview.face?.toFaceRect())
                        } else {
                            stabilizer.current()
                        }
                        preview.toUiState(
                            face = face,
                            live = liveResult,
                            recognition = recognition,
                            featureReady = facePreview.frameChecked && facePreview.feature != null,
                            matchName = if (facePreview.frameChecked) facePreview.match?.name else null,
                        )
                    }
                    .onStart { emit(openingState()) }
                    .catch { emit(failedState("打开相机失败")) }
                val finger = fingerprints.identify().onStart { emit(FingerprintMatch()) }
                combine(camera, finger) { preview, match -> preview.withFingerprint(match) }
            }
        }
    }

    private fun openingState(): MainUiState {
        return MainUiState(
            isLoading = true,
            phase = RecognitionPhase.OPENING,
            title = "正在打开相机",
            subtitle = "请稍候",
        )
    }

    private fun failedState(message: String): MainUiState {
        return MainUiState(
            phase = RecognitionPhase.FAILED,
            title = message,
            errorMessage = message,
        )
    }

    private fun DetectedFace.toFaceRect(): FaceRect {
        return FaceRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
        )
    }

    private fun RecognizePreview.toUiState(
        face: FaceRect?,
        live: LiveResult?,
        recognition: RecognitionFlow,
        featureReady: Boolean,
        matchName: String?,
    ): MainUiState {
        val session = this.face.session
        val message = when (session.error) {
            CameraError.NO_CAMERA -> "未找到相机"
            CameraError.NO_IR -> "未找到红外相机"
            CameraError.RGB_OPEN_FAILED -> "彩色相机打开失败"
            CameraError.IR_OPEN_FAILED -> "红外相机打开失败"
            null -> sdkMessage(this.face.sdkCode)
        }
        val loading = message == null && (!session.rgbOpened || !session.irOpened)
        val facePhase = when {
            loading -> RecognitionPhase.OPENING
            message != null -> RecognitionPhase.FAILED
            else -> recognition.onFrame(face != null, live?.verdict, featureReady, matchName)
        }
        val palmSuccess = !loading && message == null && palmMatched
        val showPalm = !loading && message == null && palmVisible && palmMessage.isNotBlank() &&
            facePhase != RecognitionPhase.SUCCESS
        val phase = when {
            palmSuccess -> RecognitionPhase.SUCCESS
            showPalm -> RecognitionPhase.SCANNING
            else -> facePhase
        }
        val acceptedName = recognition.acceptedName()
        val prompt = if (message == null) {
            when {
                palmSuccess -> palmTitle() to "掌静脉识别成功 · 请通行"
                showPalm -> "掌静脉" to palmMessage
                phase == RecognitionPhase.SUCCESS && acceptedName != null -> acceptedName to "请通行"
                else -> phase.prompt()
            }
        } else {
            null
        }
        return MainUiState(
            isLoading = loading,
            rgbOpened = session.rgbOpened,
            irOpened = session.irOpened,
            previewWidth = session.previewWidth,
            previewHeight = session.previewHeight,
            sensorOrientation = session.sensorOrientation,
            lensFacing = session.lensFacing,
            phase = phase,
            title = prompt?.first ?: if (loading) "正在打开相机" else message.orEmpty(),
            subtitle = prompt?.second ?: if (loading) "请稍候" else "",
            errorMessage = message,
            face = face,
        )
    }

    private fun MainUiState.withFingerprint(match: FingerprintMatch): MainUiState {
        if (match.message.isBlank()) return this
        if (match.matched) {
            val named = match.name.isNotBlank()
            return copy(
                phase = RecognitionPhase.SUCCESS,
                title = if (named) match.name else "指纹识别成功",
                subtitle = if (named) "指纹识别成功 · 请通行" else match.message,
            )
        }
        return copy(
            phase = RecognitionPhase.FAILED,
            title = "指纹识别未通过",
            subtitle = match.message,
        )
    }

    private fun MainUiState.withCard(match: CardMatch): MainUiState {
        if (match.message.isBlank()) return this
        if (match.matched) {
            val named = match.name.isNotBlank()
            return copy(
                phase = RecognitionPhase.SUCCESS,
                title = if (named) match.name else "刷卡识别成功",
                subtitle = if (named) "刷卡识别成功 · 请通行" else match.message,
            )
        }
        return copy(
            phase = RecognitionPhase.FAILED,
            title = "刷卡识别未通过",
            subtitle = match.message,
        )
    }

    private fun RecognizePreview.palmTitle(): String {
        val name = palmName
        val number = palmNumber
        return when {
            !name.isNullOrBlank() -> name
            !number.isNullOrBlank() -> "编号 $number"
            else -> "识别成功"
        }
    }

    private fun RecognitionPhase.prompt(): Pair<String, String> {
        return when (this) {
            RecognitionPhase.OPENING -> "正在打开相机" to "请稍候"
            RecognitionPhase.ALIGN -> "请看向摄像头" to "面部、手掌、指纹或刷卡"
            RecognitionPhase.SCANNING -> "正在识别" to "请保持正脸"
            RecognitionPhase.SUCCESS -> "识别成功" to "请通行"
            RecognitionPhase.FAILED -> "识别未通过" to "请正视摄像头后重试"
        }
    }

    private companion object {
        const val CARD_HOLD_MS = 2_000L
    }

    private data class PalmAuthState(
        val open: Boolean = false,
        val message: String = "",
        val busy: Boolean = false,
    )

    private fun sdkMessage(sdkCode: Int?): String? {
        return when (sdkCode) {
            null, 0 -> null
            -1 -> "算法许可无效"
            else -> "算法初始化失败"
        }
    }
}
