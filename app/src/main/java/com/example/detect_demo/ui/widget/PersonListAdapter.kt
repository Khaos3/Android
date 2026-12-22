package com.example.detect_demo.ui.widget

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.detect_demo.data.model.PersonSummary
import com.example.detect_demo.databinding.ItemPersonBinding

class PersonListAdapter(
    private val onDelete: (String) -> Unit,
) : ListAdapter<PersonSummary, PersonListAdapter.Holder>(Diff) {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemPersonBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        binding.photo.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.photo.clipToOutline = true
        return Holder(binding, onDelete)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    class Holder(
        private val binding: ItemPersonBinding,
        private val onDelete: (String) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(person: PersonSummary) {
            binding.name.text = person.name
            binding.number.text = person.number
            binding.photo.setImageBitmap(thumbnail(person.photoPath))
            binding.delete.setOnClickListener { onDelete(person.number) }
        }
    }

    private companion object {
        val Diff = object : DiffUtil.ItemCallback<PersonSummary>() {
            override fun areItemsTheSame(oldItem: PersonSummary, newItem: PersonSummary): Boolean {
                return oldItem.number == newItem.number
            }

            override fun areContentsTheSame(oldItem: PersonSummary, newItem: PersonSummary): Boolean {
                return oldItem == newItem
            }
        }

        fun thumbnail(path: String): android.graphics.Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) sample *= 2
            return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
}
