package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.FaceVerifyAP1.R
import com.FaceVerifyAP1.databinding.ActivityUserManagerBinding

class UserManagerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityUserManagerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.userManager) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.header.title.setText(R.string.menu_users)
        binding.header.back.setOnClickListener { finish() }
        binding.userEnroll.setOnClickListener {
            startActivity(Intent(this, UserEnrollActivity::class.java))
        }
        binding.userBrowse.setOnClickListener {
            startActivity(Intent(this, UserBrowseActivity::class.java))
        }
        binding.departmentManage.setOnClickListener {
            startActivity(Intent(this, DepartmentManageActivity::class.java))
        }
        binding.enrollOptions.setOnClickListener {
            startActivity(Intent(this, EnrollOptionsActivity::class.java))
        }
    }
}
