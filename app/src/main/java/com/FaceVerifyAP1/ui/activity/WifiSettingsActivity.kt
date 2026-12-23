package com.FaceVerifyAP1.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivityWifiSettingsBinding

class WifiSettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityWifiSettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWifiSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.wifiSettingsScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.comm_wifi)
        binding.header.back.setOnClickListener { finish() }
    }
}
