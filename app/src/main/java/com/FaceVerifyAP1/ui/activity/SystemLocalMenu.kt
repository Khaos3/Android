package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import android.view.View
import androidx.appcompat.app.AppCompatActivity

internal fun AppCompatActivity.bindSystemLocalMenu(
    back: View,
    time: View,
    timeOptions: View,
    language: View,
    deviceSettings: View,
    volume: View,
    palm: View,
) {
    back.setOnClickListener { finish() }
    time.setOnClickListener {
        startActivity(Intent(this, SystemTimeActivity::class.java))
    }
    timeOptions.setOnClickListener {
        startActivity(Intent(this, SystemTimeOptionsActivity::class.java))
    }
    language.setOnClickListener {
        startActivity(Intent(this, SystemLanguageActivity::class.java))
    }
    deviceSettings.setOnClickListener {
        startActivity(Intent(this, SystemDeviceSettingsActivity::class.java))
    }
    volume.setOnClickListener {
        startActivity(Intent(this, SystemVolumeActivity::class.java))
    }
    palm.setOnClickListener {
        startActivity(Intent(this, SystemPalmActivity::class.java))
    }
}
