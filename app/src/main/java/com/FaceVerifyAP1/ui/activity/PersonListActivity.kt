package com.FaceVerifyAP1.ui.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.FaceVerifyAP1.databinding.ActivityPersonListBinding
import com.FaceVerifyAP1.DetectApplication
import com.FaceVerifyAP1.ui.state.PersonListEvent
import com.FaceVerifyAP1.ui.state.PersonListUiState
import com.FaceVerifyAP1.ui.viewmodel.PersonListViewModel
import com.FaceVerifyAP1.ui.viewmodel.PersonListViewModelFactory
import com.FaceVerifyAP1.ui.widget.PersonListAdapter
import kotlinx.coroutines.launch

class PersonListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPersonListBinding
    private lateinit var viewModel: PersonListViewModel
    private val adapter = PersonListAdapter { number -> viewModel.onDeleteClicked(number) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPersonListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.personListScreen) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        viewModel = ViewModelProvider(
            this,
            PersonListViewModelFactory(application as DetectApplication),
        )[PersonListViewModel::class.java]
        binding.people.layoutManager = LinearLayoutManager(this)
        binding.people.adapter = adapter
        binding.back.setOnClickListener { finish() }
        binding.add.setOnClickListener { viewModel.onAddClicked() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.events.collect(::onEvent) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refresh()
    }

    private fun onEvent(event: PersonListEvent) {
        when (event) {
            PersonListEvent.OpenRegister -> startActivity(Intent(this, UserEnrollActivity::class.java))
        }
    }

    private fun render(state: PersonListUiState) {
        adapter.submitList(state.people)
        binding.empty.visibility = if (state.people.isEmpty()) View.VISIBLE else View.GONE
    }
}
