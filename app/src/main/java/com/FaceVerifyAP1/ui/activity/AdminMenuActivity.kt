package com.FaceVerifyAP1.ui.activity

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
import com.FaceVerifyAP1.databinding.ActivityAdminMenuBinding
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.ui.state.AdminMenuEvent
import com.FaceVerifyAP1.ui.viewmodel.AdminMenuViewModel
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
        binding.accessControlGif.setOnClickListener { viewModel.onAccessControlClicked() }
        binding.attendanceGif.setOnClickListener { viewModel.onAttendanceClicked() }
        binding.communication.setOnClickListener { viewModel.onCommunicationClicked() }
        binding.systemSettings.setOnClickListener { viewModel.onSystemSettingsClicked() }
        binding.systemInfo.setOnClickListener { viewModel.onSystemInfoClicked() }
        binding.dataManage.setOnClickListener { viewModel.onDataManageClicked() }
        binding.exportRecords.setOnClickListener { viewModel.onExportRecordsClicked() }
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
            AdminMenuEvent.OpenAccessControl -> {
                startActivity(Intent(this, AccessControlActivity::class.java))
            }
            AdminMenuEvent.OpenAttendance -> {
                startActivity(Intent(this, AttendanceActivity::class.java))
            }
            AdminMenuEvent.OpenCommunication -> {
                startActivity(Intent(this, CommunicationActivity::class.java))
            }
            AdminMenuEvent.OpenSystemSettings -> {
                startActivity(Intent(this, SystemSettingsActivity::class.java))
            }
            AdminMenuEvent.OpenSystemInfo -> {
                startActivity(Intent(this, SystemInfoActivity::class.java))
            }
            AdminMenuEvent.OpenDataManage -> {
                startActivity(Intent(this, DataManageActivity::class.java))
            }
            AdminMenuEvent.OpenExportRecords -> {
                startActivity(Intent(this, ExportRecordsActivity::class.java))
            }
        }
    }
}
