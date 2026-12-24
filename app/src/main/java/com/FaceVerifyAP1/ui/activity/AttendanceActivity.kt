package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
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
import com.FaceVerifyAP1.databinding.ActivityAttendanceBinding
import com.FaceVerifyAP1.ui.state.AttendanceUiState
import com.FaceVerifyAP1.ui.viewmodel.AttendanceViewModel
import kotlinx.coroutines.launch

class AttendanceActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAttendanceBinding
    private lateinit var viewModel: AttendanceViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAttendanceBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.attendanceScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(this)[AttendanceViewModel::class.java]
        binding.header.back.setOnClickListener { finish() }
        binding.tabRules.setOnClickListener { viewModel.onRulesClicked() }
        binding.tabRecords.setOnClickListener { viewModel.onRecordsClicked() }
        binding.questionnaire.setOnClickListener {
            startActivity(Intent(this, QuestionnaireActivity::class.java))
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: AttendanceUiState) {
        val showRecords = state.showRecords
        binding.header.title.setText(if (showRecords) R.string.attend_records else R.string.menu_attendance)
        binding.rulesPanel.visibility = if (showRecords) View.GONE else View.VISIBLE
        binding.recordsPanel.visibility = if (showRecords) View.VISIBLE else View.GONE
        binding.tabRules.background = ContextCompat.getDrawable(
            this,
            if (showRecords) R.drawable.bg_ui_tab_clip else R.drawable.bg_ui_tab_active,
        )
        binding.tabRecords.background = ContextCompat.getDrawable(
            this,
            if (showRecords) R.drawable.bg_ui_tab_active else R.drawable.bg_ui_tab_clip,
        )
        binding.tabRules.setTextColor(ContextCompat.getColor(this, if (showRecords) R.color.ui_tab_idle else R.color.white))
        binding.tabRecords.setTextColor(ContextCompat.getColor(this, if (showRecords) R.color.white else R.color.ui_tab_idle))
        binding.tabRules.setTypeface(null, if (showRecords) Typeface.NORMAL else Typeface.BOLD)
        binding.tabRecords.setTypeface(null, if (showRecords) Typeface.BOLD else Typeface.NORMAL)
    }
}
