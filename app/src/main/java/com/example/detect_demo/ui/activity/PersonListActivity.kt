package com.example.detect_demo.ui.activity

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
import com.example.detect_demo.databinding.ActivityPersonListBinding
import com.example.detect_demo.DetectApplication
import com.example.detect_demo.ui.state.PersonListEvent
import com.example.detect_demo.ui.state.PersonListUiState
import com.example.detect_demo.ui.viewmodel.PersonListViewModel
import com.example.detect_demo.ui.viewmodel.PersonListViewModelFactory
import com.example.detect_demo.ui.widget.PersonListAdapter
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
            PersonListEvent.OpenRegister -> startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun render(state: PersonListUiState) {
        adapter.submitList(state.people)
        binding.empty.visibility = if (state.people.isEmpty()) View.VISIBLE else View.GONE
    }
}
