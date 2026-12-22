package com.example.detect_demo.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.detect_demo.databinding.FragmentFingerprintEnrollBinding
import com.example.detect_demo.ui.state.RegisterUiState
import com.example.detect_demo.ui.viewmodel.RegisterViewModel
import kotlinx.coroutines.launch

class FingerprintEnrollFragment : Fragment() {
    private var binding: FragmentFingerprintEnrollBinding? = null
    private lateinit var viewModel: RegisterViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val viewBinding = FragmentFingerprintEnrollBinding.inflate(inflater, container, false)
        binding = viewBinding
        return viewBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val viewBinding = binding ?: return
        viewModel = ViewModelProvider(requireActivity())[RegisterViewModel::class.java]
        viewBinding.fingerprintEnrollConfirm.setOnClickListener { viewModel.onFingerprintEnrollConfirmed() }
        viewBinding.fingerprintEnrollCancel.setOnClickListener { viewModel.onFingerprintEnrollCancelled() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render(state: RegisterUiState) {
        val viewBinding = binding ?: return
        viewBinding.fingerprintEnrollMessage.text = state.fingerprintMessage.orEmpty()
        val finished = state.fingerprintCaptured && !state.fingerprintEnrolling
        viewBinding.fingerprintEnrollConfirm.isEnabled = finished
        viewBinding.fingerprintEnrollConfirm.alpha = if (finished) 1f else 0.45f
    }
}
