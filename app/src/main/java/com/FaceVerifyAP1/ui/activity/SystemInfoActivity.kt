package com.FaceVerifyAP1.ui.activity

import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivitySystemInfoBinding
import com.FaceVerifyAP1.ui.state.SystemInfoUiState
import com.FaceVerifyAP1.ui.viewmodel.SystemInfoViewModel
import kotlinx.coroutines.launch

class SystemInfoActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySystemInfoBinding
    private lateinit var viewModel: SystemInfoViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySystemInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.systemInfoScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(this)[SystemInfoViewModel::class.java]
        binding.header.back.setOnClickListener { finish() }
        binding.tabCapacity.setOnClickListener { viewModel.onCapacityClicked() }
        binding.tabDevice.setOnClickListener { viewModel.onDeviceClicked() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: SystemInfoUiState) {
        val showDevice = state.showDevice
        binding.header.title.setText(if (showDevice) R.string.info_device else R.string.menu_about)
        binding.capacityPanel.visibility = if (showDevice) View.GONE else View.VISIBLE
        binding.devicePanel.visibility = if (showDevice) View.VISIBLE else View.GONE
        bindTab(binding.tabCapacity, !showDevice)
        bindTab(binding.tabDevice, showDevice)
    }

    private fun bindTab(tab: TextView, selected: Boolean) {
        tab.background = ContextCompat.getDrawable(
            this,
            if (selected) R.drawable.bg_ui_tab_active else R.drawable.bg_ui_tab_clip,
        )
        tab.setTextColor(ContextCompat.getColor(this, if (selected) R.color.white else R.color.ui_tab_idle))
        tab.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }
}
