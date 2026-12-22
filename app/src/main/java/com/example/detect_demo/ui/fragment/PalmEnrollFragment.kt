package com.example.detect_demo.ui.fragment

import android.graphics.SurfaceTexture
import android.os.Bundle
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.detect_demo.databinding.FragmentPalmEnrollBinding
import com.example.detect_demo.ui.state.RegisterUiState
import com.example.detect_demo.ui.viewmodel.RegisterViewModel
import kotlinx.coroutines.launch

class PalmEnrollFragment : Fragment() {
    private var binding: FragmentPalmEnrollBinding? = null
    private lateinit var viewModel: RegisterViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val viewBinding = FragmentPalmEnrollBinding.inflate(inflater, container, false)
        binding = viewBinding
        return viewBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val viewBinding = binding ?: return
        viewModel = ViewModelProvider(requireActivity())[RegisterViewModel::class.java]
        viewBinding.palmPreviewFrame.outlineProvider = ViewOutlineProvider.BACKGROUND
        viewBinding.palmPreviewFrame.clipToOutline = true
        viewBinding.palmPreview.surfaceTextureListener = previewListener
        if (viewBinding.palmPreview.isAvailable) {
            viewBinding.palmPreview.surfaceTexture?.let(viewModel::onPreviewSurfaceReady)
        }
        viewBinding.palmEnrollConfirm.setOnClickListener { viewModel.onPalmEnrollConfirmed() }
        viewBinding.palmEnrollCancel.setOnClickListener { viewModel.onPalmEnrollCancelled() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    override fun onDestroyView() {
        viewModel.onPreviewSurfaceReady(null)
        binding = null
        super.onDestroyView()
    }

    private fun render(state: RegisterUiState) {
        val viewBinding = binding ?: return
        if (state.previewWidth > 0 && state.previewHeight > 0) {
            viewBinding.palmPreview.setPreview(
                state.previewWidth,
                state.previewHeight,
                state.sensorOrientation,
                state.lensFacing,
            )
            viewBinding.palmPreviewHint.visibility = View.GONE
        } else {
            viewBinding.palmPreviewHint.visibility = View.VISIBLE
        }
        viewBinding.palmEnrollMessage.text = state.palmMessage.orEmpty()
        val finished = state.palmCaptured && !state.palmEnrolling
        viewBinding.palmEnrollActions.visibility = View.VISIBLE
        viewBinding.palmEnrollConfirm.visibility = View.VISIBLE
        viewBinding.palmEnrollConfirm.isEnabled = finished
        viewBinding.palmEnrollConfirm.alpha = if (finished) 1f else 0.45f
        viewBinding.palmEnrollCancel.isEnabled = true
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
}
