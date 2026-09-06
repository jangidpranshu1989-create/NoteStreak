package com.notestreak.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.databinding.ItemNoteBinding
import com.notestreak.models.Note
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotesAdapter(
    private val onClick: (Note) -> Unit,
    private val onMenuClick: (Note, View) -> Unit
) : RecyclerView.Adapter<NotesAdapter.NoteViewHolder>() {

    private var notes = listOf<Note>()
    private val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    fun submitList(newList: List<Note>) {
        notes = newList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val binding = ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(notes[position])
    }

    override fun getItemCount() = notes.size

    inner class NoteViewHolder(private val binding: ItemNoteBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(note: Note) {
            binding.tvTitle.text = note.title.ifEmpty { "Untitled" }
            binding.tvContentPreview.text = note.content
            
            val updatedStr = dateFormat.format(Date(note.updatedAt))
            var meta = "Updated: \$updatedStr"
            if (!note.subject.isNullOrEmpty()) {
                meta += " • \$note.subject"
            }
            binding.tvMetadata.text = meta
            
            binding.ivFavorite.visibility = if (note.isFavorite) View.VISIBLE else View.GONE
            
            binding.root.setOnClickListener { onClick(note) }
            binding.btnMenu.setOnClickListener { onMenuClick(note, it) }
        }
    }
}
