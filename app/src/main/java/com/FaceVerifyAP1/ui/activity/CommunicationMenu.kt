package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.FaceVerifyAP1.databinding.ActivityCommunicationBinding

internal fun AppCompatActivity.bindCommunicationMenu(binding: ActivityCommunicationBinding) {
    binding.header.back.setOnClickListener { finish() }
    binding.commSettings.setOnClickListener {
        startActivity(Intent(this, CommSettingsActivity::class.java))
    }
    binding.serverSettings.setOnClickListener {
        startActivity(Intent(this, ServerSettingsActivity::class.java))
    }
    binding.wifiSettings.setOnClickListener {
        startActivity(Intent(this, WifiSettingsActivity::class.java))
    }
    binding.ethernetSettings.setOnClickListener {
        startActivity(Intent(this, EthernetSettingsActivity::class.java))
    }
    binding.ipAddress.setOnClickListener {
        startActivity(Intent(this, IpAddressActivity::class.java))
    }
    binding.embeddedServer.setOnClickListener {
        startActivity(Intent(this, EmbeddedServerActivity::class.java))
    }
}
