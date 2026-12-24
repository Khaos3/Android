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
import com.FaceVerifyAP1.databinding.ActivitySystemSettingsBinding
import com.FaceVerifyAP1.ui.state.SystemSettingsTab
import com.FaceVerifyAP1.ui.state.SystemSettingsUiState
import com.FaceVerifyAP1.ui.viewmodel.SystemSettingsViewModel
import kotlinx.coroutines.launch

class SystemSettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySystemSettingsBinding
    private lateinit var viewModel: SystemSettingsViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySystemSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.systemSettingsScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(this)[SystemSettingsViewModel::class.java]
        bindSystemLocalMenu(
            back = binding.header.back,
            time = binding.systemTime,
            timeOptions = binding.systemTimeOptions,
            language = binding.systemLanguage,
            deviceSettings = binding.systemDeviceSettings,
            volume = binding.systemVolume,
            palm = binding.systemPalm,
        )
        binding.tabLocal.setOnClickListener { viewModel.onLocalClicked() }
        binding.tabAdvanced.setOnClickListener { viewModel.onAdvancedClicked() }
        binding.tabAds.setOnClickListener { viewModel.onAdsClicked() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: SystemSettingsUiState) {
        val tab = state.tab
        binding.header.title.setText(
            when (tab) {
                SystemSettingsTab.Local -> R.string.menu_system
                SystemSettingsTab.Advanced -> R.string.system_advanced
                SystemSettingsTab.Ads -> R.string.system_ads
            },
        )
        binding.localPanel.visibility = if (tab == SystemSettingsTab.Local) View.VISIBLE else View.GONE
        binding.advancedPanel.visibility = if (tab == SystemSettingsTab.Advanced) View.VISIBLE else View.GONE
        binding.adsPanel.visibility = if (tab == SystemSettingsTab.Ads) View.VISIBLE else View.GONE
        bindTab(binding.tabLocal, tab == SystemSettingsTab.Local)
        bindTab(binding.tabAdvanced, tab == SystemSettingsTab.Advanced)
        bindTab(binding.tabAds, tab == SystemSettingsTab.Ads)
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
