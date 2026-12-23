package com.FaceVerifyAP1.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivityEmbeddedServerBinding

class EmbeddedServerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEmbeddedServerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEmbeddedServerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.embeddedServerScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.comm_embedded)
        binding.header.back.setOnClickListener { finish() }
    }
}
