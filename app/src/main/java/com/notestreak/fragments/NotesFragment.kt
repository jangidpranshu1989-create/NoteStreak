package com.notestreak.fragments

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.notestreak.AppDatabase
import com.notestreak.NoteEditorActivity
import com.notestreak.R
import com.notestreak.adapters.NotesAdapter
import com.notestreak.databinding.FragmentNotesBinding
import com.notestreak.models.Note

class NotesFragment : Fragment() {

    private var _binding: FragmentNotesBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: NotesAdapter
    
    private var allNotes = listOf<Note>()
    private var currentFilter = "All"
    private var searchQuery = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = NotesAdapter(
            onClick = { note ->
                val intent = Intent(requireContext(), NoteEditorActivity::class.java)
                intent.putExtra("EXTRA_NOTE_ID", note.id)
                startActivity(intent)
            },
            onMenuClick = { note, anchor -> showPopupMenu(note, anchor) }
        )

        binding.rvNotes.layoutManager = LinearLayoutManager(requireContext())
        binding.rvNotes.adapter = adapter

        binding.fabAddNote.setOnClickListener {
            startActivity(Intent(requireContext(), NoteEditorActivity::class.java))
        }
        
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s.toString().trim()
                applyFilters()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
        
        binding.chipAll.setOnClickListener { setFilter("All") }
        binding.chipFavorites.setOnClickListener { setFilter("Favorites") }
        binding.chipSubjects.setOnClickListener { setFilter("Subjects") }
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun loadData() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val cursor = db.rawQuery("SELECT id, title, content, subject, is_favorite, updated_at, reminder_time, sound_uri FROM notes ORDER BY updated_at DESC", null)
        val list = mutableListOf<Note>()
        while (cursor.moveToNext()) {
            list.add(
                Note(
                    id = cursor.getLong(0),
                    title = cursor.getString(1),
                    content = cursor.getString(2),
                    subject = cursor.getString(3),
                    isFavorite = cursor.getInt(4) == 1,
                    updatedAt = cursor.getLong(5),
                    reminderTime = cursor.getLong(6).takeIf { it > 0 },
                    soundUri = cursor.getString(7)
                )
            )
        }
        cursor.close()
        allNotes = list
        applyFilters()
    }
    
    private fun setFilter(filter: String) {
        currentFilter = filter
        binding.chipAll.setBackgroundResource(if (filter == "All") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipFavorites.setBackgroundResource(if (filter == "Favorites") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipSubjects.setBackgroundResource(if (filter == "Subjects") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        applyFilters()
    }

    private fun applyFilters() {
        var filtered = allNotes
        if (searchQuery.isNotEmpty()) {
            filtered = filtered.filter { 
                it.title.contains(searchQuery, ignoreCase = true) || it.content.contains(searchQuery, ignoreCase = true)
            }
        }
        when (currentFilter) {
            "Favorites" -> filtered = filtered.filter { it.isFavorite }
            "Subjects" -> filtered = filtered.filter { !it.subject.isNullOrEmpty() }.sortedBy { it.subject }
        }
        adapter.submitList(filtered)
    }

    private fun showPopupMenu(note: Note, anchor: View) {
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(0, 1, 0, "Edit")
        popup.menu.add(0, 2, 1, if (note.isFavorite) "Unfavorite" else "Favorite")
        popup.menu.add(0, 3, 2, "Delete")
        
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    val intent = Intent(requireContext(), NoteEditorActivity::class.java)
                    intent.putExtra("EXTRA_NOTE_ID", note.id)
                    startActivity(intent)
                    true
                }
                2 -> {
                    val db = AppDatabase.getInstance(requireContext()).writableDatabase
                    val newFav = if (note.isFavorite) 0 else 1
                    db.execSQL("UPDATE notes SET is_favorite = ? WHERE id = ?", arrayOf(newFav, note.id))
                    loadData()
                    true
                }
                3 -> {
                    AlertDialog.Builder(requireContext())
                        .setTitle("Delete Note")
                        .setMessage("Are you sure?")
                        .setPositiveButton("Delete") { _, _ ->
                            val db = AppDatabase.getInstance(requireContext()).writableDatabase
                            db.execSQL("DELETE FROM notes WHERE id = ?", arrayOf(note.id))
                            loadData()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
