package com.example.detect_demo.ui.activity

import android.content.Intent
import android.graphics.drawable.Animatable
import android.graphics.ImageDecoder
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelProvider
import com.example.detect_demo.databinding.ActivityAdminMenuBinding
import com.example.detect_demo.R
import com.example.detect_demo.ui.state.AdminMenuEvent
import com.example.detect_demo.ui.viewmodel.AdminMenuViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminMenuActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAdminMenuBinding
    private lateinit var viewModel: AdminMenuViewModel
    private val gifs = mutableListOf<Animatable>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.adminMenu) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(this)[AdminMenuViewModel::class.java]
        binding.back.setOnClickListener { finish() }
        binding.UserManger.setOnClickListener { viewModel.onUserManagerClicked() }
        playGif(binding.userManagerGif, R.drawable.user_manager)
        playGif(binding.accessControlGif, R.drawable.access_control)
        playGif(binding.attendanceGif, R.drawable.attendance)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect(::onEvent)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        gifs.forEach { it.start() }
    }

    override fun onStop() {
        gifs.forEach { it.stop() }
        super.onStop()
    }

    private fun playGif(view: ImageView, resId: Int) {
        view.post {
            if (isDestroyed) return@post
            lifecycleScope.launch(Dispatchers.Default) {
                val source = ImageDecoder.createSource(resources, resId)
                val drawable = ImageDecoder.decodeDrawable(source)
                withContext(Dispatchers.Main) {
                    if (isDestroyed) return@withContext
                    view.setImageDrawable(drawable)
                    val anim = drawable as? Animatable ?: return@withContext
                    gifs += anim
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) anim.start()
                }
            }
        }
    }

    private fun onEvent(event: AdminMenuEvent) {
        when (event) {
            AdminMenuEvent.OpenUserManager -> {
                startActivity(Intent(this, UserManagerActivity::class.java))
            }
        }
    }
}
