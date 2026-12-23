package com.FaceVerifyAP1.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivitySystemTimeBinding

class SystemTimeActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySystemTimeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySystemTimeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.systemTimeScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.system_time)
        bindSystemLocalMenu(
            back = binding.header.back,
            time = binding.systemTime,
            timeOptions = binding.systemTimeOptions,
            language = binding.systemLanguage,
            deviceSettings = binding.systemDeviceSettings,
            volume = binding.systemVolume,
            palm = binding.systemPalm,
        )
    }
}
