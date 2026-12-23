package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivityAccessControlBinding

class AccessControlActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAccessControlBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAccessControlBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.accessControlScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.menu_access)
        binding.header.back.setOnClickListener { finish() }
        binding.accessSettings.setOnClickListener {
            startActivity(Intent(this, AccessSettingsActivity::class.java))
        }
        binding.dayPeriod.setOnClickListener {
            startActivity(Intent(this, DayPeriodActivity::class.java))
        }
        binding.weekPeriod.setOnClickListener {
            startActivity(Intent(this, WeekPeriodActivity::class.java))
        }
        binding.doorOpenPeriod.setOnClickListener {
            startActivity(Intent(this, DoorOpenPeriodActivity::class.java))
        }
        binding.unlockCombo.setOnClickListener {
            startActivity(Intent(this, UnlockComboActivity::class.java))
        }
    }
}
