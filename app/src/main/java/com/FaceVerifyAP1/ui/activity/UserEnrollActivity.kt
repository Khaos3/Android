package com.FaceVerifyAP1.ui.activity

import android.content.pm.PackageManager
import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelProvider
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivityUserEnrollBinding
import com.FaceVerifyAP1.DetectApplication
import com.FaceVerifyAP1.ui.fragment.FingerprintEnrollFragment
import com.FaceVerifyAP1.ui.fragment.PalmAuthFragment
import com.FaceVerifyAP1.ui.fragment.PalmEnrollFragment
import com.FaceVerifyAP1.ui.state.RegisterEvent
import com.FaceVerifyAP1.ui.state.RegisterUiState
import com.FaceVerifyAP1.ui.viewmodel.RegisterViewModel
import com.FaceVerifyAP1.ui.viewmodel.RegisterViewModelFactory
import java.io.File
import kotlinx.coroutines.launch

class UserEnrollActivity : AppCompatActivity() {
    private lateinit var binding: ActivityUserEnrollBinding
    private lateinit var viewModel: RegisterViewModel
    private var pendingPhoto: String? = null
    private var shownPhoto: String? = null
    private var pendingPalmEnroll = false

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onCameraPermissionResult(granted)
        if (granted && pendingCapture) {
            pendingCapture = false
            launchCamera()
        } else if (granted && pendingPalmEnroll) {
            pendingPalmEnroll = false
            viewModel.onPalmEnrollClicked()
        } else if (!granted) {
            pendingCapture = false
            pendingPalmEnroll = false
            viewModel.onCameraDenied()
        }
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { saved ->
        pendingPhoto?.let { viewModel.onPhotoCaptured(it, saved) }
    }

    private var pendingCapture = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserEnrollBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.userEnrollScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.register_title)
        binding.photoFrame.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.photoFrame.clipToOutline = true
        binding.palmGuideFrame.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.palmGuideFrame.clipToOutline = true
        binding.fingerprintGuideFrame.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.fingerprintGuideFrame.clipToOutline = true
        binding.cardGuideFrame.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.cardGuideFrame.clipToOutline = true
        viewModel = ViewModelProvider(
            this,
            RegisterViewModelFactory(application as DetectApplication),
        )[RegisterViewModel::class.java]
        viewModel.onDisplayRotation(display?.rotation ?: Surface.ROTATION_0)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(Manifest.permission.CAMERA)
        } else {
            viewModel.onCameraPermissionResult(true)
        }
        binding.header.back.setOnClickListener { finish() }
        binding.cancel.setOnClickListener { finish() }
        binding.photoFrame.setOnClickListener { viewModel.onPhotoClicked() }
        binding.capture.setOnClickListener { viewModel.onPhotoClicked() }
        binding.palmEnroll.setOnClickListener { openPalmEnroll() }
        binding.fingerprintEnroll.setOnClickListener { viewModel.onFingerprintEnrollClicked() }
        binding.confirm.setOnClickListener {
            viewModel.onConfirm(
                binding.nameInput.text.toString(),
                binding.numberInput.text.toString(),
            )
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val state = viewModel.uiState.value
                    when {
                        state.palmAuthOpen -> viewModel.onPalmAuthCancel()
                        state.palmEnrollOpen -> viewModel.onPalmEnrollCancelled()
                        state.fingerprintEnrollOpen -> viewModel.onFingerprintEnrollCancelled()
                        else -> finish()
                    }
                }
            },
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.events.collect(::onEvent) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onDisplayRotation(display?.rotation ?: Surface.ROTATION_0)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            viewModel.onCameraPermissionResult(true)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenStarted()
    }

    override fun onPause() {
        viewModel.onScreenStopped()
        super.onPause()
    }

    private fun openPalmEnroll() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            viewModel.onPalmEnrollClicked()
        } else {
            pendingPalmEnroll = true
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun onEvent(event: RegisterEvent) {
        when (event) {
            RegisterEvent.CapturePhoto -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchCamera()
                } else {
                    pendingCapture = true
                    cameraPermission.launch(Manifest.permission.CAMERA)
                }
            }
            RegisterEvent.Saved -> finish()
        }
    }

    private fun launchCamera() {
        val file = viewModel.captureFile()
        pendingPhoto = file.absolutePath
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        try {
            takePicture.launch(uri)
        } catch (_: Exception) {
            viewModel.onCameraUnavailable()
        }
    }

    private fun render(state: RegisterUiState) {
        if (state.photoPath != shownPhoto) {
            shownPhoto = state.photoPath
            if (state.photoPath == null) {
                binding.photo.setImageDrawable(null)
                binding.photoHint.visibility = View.VISIBLE
            } else {
                binding.photo.setImageURI(Uri.fromFile(File(state.photoPath)))
                binding.photoHint.visibility = View.GONE
            }
        }
        binding.palmMessage.text = when {
            state.palmCaptured -> getString(R.string.register_palm_captured)
            !state.palmError.isNullOrBlank() -> state.palmError
            else -> getString(R.string.register_palm_hint)
        }
        binding.fingerprintMessage.text = when {
            state.fingerprintCaptured -> getString(R.string.register_fingerprint_captured)
            !state.fingerprintMessage.isNullOrBlank() -> state.fingerprintMessage
            else -> getString(R.string.register_fingerprint_hint)
        }
        binding.cardMessage.text = when {
            !state.cardError.isNullOrBlank() -> state.cardError
            state.cardCaptured -> getString(R.string.register_card_captured)
            else -> getString(R.string.register_card_hint)
        }
        binding.cardMessage.setTextColor(
            ContextCompat.getColor(
                this,
                when {
                    !state.cardError.isNullOrBlank() -> R.color.hud_scan
                    state.cardCaptured -> R.color.hud_success
                    else -> R.color.hud_subtitle
                },
            ),
        )
        binding.cardGuide.visibility = View.GONE
        if (state.cardCaptured && state.cardNumber.isNotBlank()) {
            binding.cardNumber.visibility = View.VISIBLE
            binding.cardNumber.text = state.cardNumber
        } else {
            binding.cardNumber.visibility = View.GONE
        }
        renderEnrollButton(binding.palmEnroll, state.palmCaptured)
        renderEnrollButton(binding.fingerprintEnroll, state.fingerprintCaptured)
        when {
            !state.errorMessage.isNullOrBlank() -> {
                binding.message.text = state.errorMessage
                binding.message.setTextColor(ContextCompat.getColor(this, R.color.hud_scan))
            }
            state.photoPath != null -> {
                binding.message.setText(R.string.register_photo_ready)
                binding.message.setTextColor(ContextCompat.getColor(this, R.color.hud_success))
            }
            else -> {
                binding.message.text = ""
            }
        }
        syncEnrollFragments(state.palmEnrollOpen, state.fingerprintEnrollOpen, state.palmAuthOpen)
        val busy = state.isSaving || state.palmEnrollOpen || state.fingerprintEnrollOpen || state.palmAuthOpen
        binding.capture.isEnabled = !busy
        binding.photoFrame.isEnabled = !busy
        binding.palmEnroll.isEnabled = !busy
        binding.fingerprintEnroll.isEnabled = !busy
        binding.confirm.isEnabled = !busy
        binding.cancel.isEnabled = !state.palmEnrollOpen && !state.fingerprintEnrollOpen && !state.palmAuthOpen
        binding.nameInput.isEnabled = !state.isSaving
        binding.numberInput.isEnabled = !state.isSaving
    }

    private fun renderEnrollButton(button: TextView, captured: Boolean) {
        if (captured) {
            button.setText(R.string.register_enrolled_again)
            button.setTextColor(ContextCompat.getColor(this, R.color.hud_success))
            button.textSize = 16f
        } else {
            button.setText(R.string.palm_register_enroll)
            button.setTextColor(ContextCompat.getColor(this, R.color.white))
            button.textSize = 16f
        }
    }

    private fun syncEnrollFragments(palmOpen: Boolean, fingerprintOpen: Boolean, authOpen: Boolean) {
        val palm = supportFragmentManager.findFragmentByTag(PALM_ENROLL_TAG)
        val fingerprint = supportFragmentManager.findFragmentByTag(FINGERPRINT_ENROLL_TAG)
        val auth = supportFragmentManager.findFragmentByTag(PALM_AUTH_TAG)
        binding.palmEnrollContainer.visibility =
            if (palmOpen || fingerprintOpen || authOpen) View.VISIBLE else View.GONE
        val transaction = supportFragmentManager.beginTransaction()
        var changed = false
        if (authOpen && auth == null) {
            transaction.replace(binding.palmEnrollContainer.id, PalmAuthFragment(), PALM_AUTH_TAG)
            changed = true
        } else if (!authOpen && auth != null) {
            transaction.remove(auth)
            changed = true
        }
        if (palmOpen && palm == null) {
            transaction.replace(binding.palmEnrollContainer.id, PalmEnrollFragment(), PALM_ENROLL_TAG)
            changed = true
        } else if (!palmOpen && palm != null) {
            transaction.remove(palm)
            changed = true
        }
        if (fingerprintOpen && fingerprint == null) {
            transaction.replace(binding.palmEnrollContainer.id, FingerprintEnrollFragment(), FINGERPRINT_ENROLL_TAG)
            changed = true
        } else if (!fingerprintOpen && fingerprint != null) {
            transaction.remove(fingerprint)
            changed = true
        }
        if (changed) transaction.commit()
    }

    private companion object {
        const val PALM_ENROLL_TAG = "palm_enroll"
        const val FINGERPRINT_ENROLL_TAG = "fingerprint_enroll"
        const val PALM_AUTH_TAG = "palm_auth"
    }
}
