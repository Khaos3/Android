package com.FaceVerifyAP1.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.FaceVerifyAP1.databinding.FragmentPalmAuthBinding
import com.FaceVerifyAP1.ui.activity.UserEnrollActivity
import com.FaceVerifyAP1.ui.viewmodel.MainViewModel
import com.FaceVerifyAP1.ui.viewmodel.RegisterViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PalmAuthFragment : Fragment() {
    private var binding: FragmentPalmAuthBinding? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val viewBinding = FragmentPalmAuthBinding.inflate(inflater, container, false)
        binding = viewBinding
        return viewBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val viewBinding = binding ?: return
        val register = requireActivity() is UserEnrollActivity
        val state: Flow<AuthView>
        if (register) {
            val viewModel = ViewModelProvider(requireActivity())[RegisterViewModel::class.java]
            viewBinding.authConfirm.setOnClickListener {
                viewModel.onPalmAuthConfirm(viewBinding.authCode.text?.toString().orEmpty())
            }
            viewBinding.authCancel.setOnClickListener { viewModel.onPalmAuthCancel() }
            state = viewModel.uiState.map { AuthView(it.palmAuthMessage, it.palmAuthBusy) }
        } else {
            val viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
            viewBinding.authConfirm.setOnClickListener {
                viewModel.onPalmAuthConfirm(viewBinding.authCode.text?.toString().orEmpty())
            }
            viewBinding.authCancel.setOnClickListener { viewModel.onPalmAuthCancel() }
            state = viewModel.uiState.map { AuthView(it.palmAuthMessage, it.palmAuthBusy) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                state.collect(::render)
            }
        }
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render(state: AuthView) {
        val viewBinding = binding ?: return
        viewBinding.authMessage.text = state.message
        viewBinding.authConfirm.isEnabled = !state.busy
        viewBinding.authCancel.isEnabled = !state.busy
        viewBinding.authCode.isEnabled = !state.busy
        viewBinding.authConfirm.alpha = if (state.busy) 0.45f else 1f
    }

    private data class AuthView(
        val message: String,
        val busy: Boolean,
    )
}
