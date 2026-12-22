package com.example.detect_demo.ui.activity

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.Manifest
import android.os.Bundle
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelProvider
import com.example.detect_demo.databinding.ActivityMainBinding
import com.example.detect_demo.ui.fragment.PalmAuthFragment
import com.example.detect_demo.ui.state.MainEvent
import com.example.detect_demo.ui.state.MainUiState
import com.example.detect_demo.ui.viewmodel.MainViewModel
import com.example.detect_demo.ui.viewmodel.MainViewModelFactory
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MainViewModel

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onCameraPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        val hudBottom = binding.hud.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.hud) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, 0, bars.right, hudBottom + bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(applicationContext),
        )[MainViewModel::class.java]
        viewModel.onDisplayRotation(display?.rotation ?: Surface.ROTATION_0)
        binding.preview.surfaceTextureListener = previewListener
        if (binding.preview.isAvailable) {
            binding.preview.surfaceTexture?.let(viewModel::onPreviewSurfaceReady)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
        binding.register.setOnClickListener { viewModel.onRegisterClicked() }
        binding.setting.setOnClickListener { viewModel.onSettingsClicked() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (viewModel.uiState.value.palmAuthOpen) {
                        viewModel.onPalmAuthCancel()
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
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

    private fun onEvent(event: MainEvent) {
        when (event) {
            MainEvent.OpenMenu -> startActivity(Intent(this, AdminMenuActivity::class.java))
            MainEvent.OpenRegister -> startActivity(Intent(this, PersonListActivity::class.java))
        }
    }

    private fun render(state: MainUiState) {
        syncPalmAuth(state.palmAuthOpen)
        binding.promptBanner.setPrompt(state.phase, state.title, state.subtitle)
        binding.faceOverlay.setScene(state.phase)
        if (state.previewWidth > 0 && state.previewHeight > 0) {
            binding.preview.setPreview(
                state.previewWidth,
                state.previewHeight,
                state.sensorOrientation,
                state.lensFacing,
            )
        }
    }

    private fun syncPalmAuth(open: Boolean) {
        val existing = supportFragmentManager.findFragmentByTag(PALM_AUTH_TAG)
        binding.palmAuthContainer.visibility = if (open) View.VISIBLE else View.GONE
        if (open && existing == null) {
            supportFragmentManager.beginTransaction()
                .replace(binding.palmAuthContainer.id, PalmAuthFragment(), PALM_AUTH_TAG)
                .commit()
        } else if (!open && existing != null) {
            supportFragmentManager.beginTransaction().remove(existing).commit()
        }
    }

    private val previewListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            viewModel.onPreviewSurfaceReady(surface)
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            viewModel.onPreviewSurfaceReady(null)
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    }

    private companion object {
        const val PALM_AUTH_TAG = "palm_auth"
    }
}
