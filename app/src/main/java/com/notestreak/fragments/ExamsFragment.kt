package com.notestreak.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.notestreak.AppDatabase
import com.notestreak.ExamDetailActivity
import com.notestreak.ExamEditorActivity
import com.notestreak.R
import com.notestreak.adapters.ExamsAdapter
import com.notestreak.databinding.FragmentExamsBinding
import com.notestreak.models.Exam

class ExamsFragment : Fragment() {

    private var _binding: FragmentExamsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ExamsAdapter
    
    private var allExams = listOf<Exam>()
    private var currentFilter = "All"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentExamsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ExamsAdapter(
            onClick = { exam ->
                val intent = Intent(requireContext(), ExamDetailActivity::class.java)
                intent.putExtra("EXTRA_EXAM_ID", exam.id)
                startActivity(intent)
            }
        )

        binding.rvExams.layoutManager = LinearLayoutManager(requireContext())
        binding.rvExams.adapter = adapter

        binding.fabAddExam.setOnClickListener {
            startActivity(Intent(requireContext(), ExamEditorActivity::class.java))
        }

        binding.chipAll.setOnClickListener { setFilter("All") }
        binding.chipUpcoming.setOnClickListener { setFilter("Upcoming") }
        binding.chipCompleted.setOnClickListener { setFilter("Completed") }
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun loadData() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val cursor = db.rawQuery("SELECT id, subject, test_name, date_millis, marks_obtained, total_marks, notes FROM exams ORDER BY date_millis DESC", null)
        val list = mutableListOf<Exam>()
        var totalMarksAll = 0f
        var obtainedMarksAll = 0f

        while (cursor.moveToNext()) {
            val exam = Exam(
                id = cursor.getLong(0),
                subject = cursor.getString(1),
                testName = cursor.getString(2),
                dateMillis = cursor.getLong(3),
                marksObtained = cursor.getFloat(4),
                totalMarks = cursor.getFloat(5),
                notes = cursor.getString(6)
            )
            list.add(exam)
            if (exam.dateMillis <= System.currentTimeMillis()) {
                obtainedMarksAll += exam.marksObtained
                totalMarksAll += exam.totalMarks
            }
        }
        cursor.close()
        
        allExams = list
        
        binding.tvTotalTests.text = list.count { it.dateMillis <= System.currentTimeMillis() }.toString()
        if (totalMarksAll > 0) {
            val avgPct = (obtainedMarksAll / totalMarksAll) * 100
            binding.tvAvgScore.text = String.format("%.1f%%", avgPct)
        } else {
            binding.tvAvgScore.text = "0.0%"
        }
        
        applyFilters()
    }

    private fun setFilter(filter: String) {
        currentFilter = filter
        binding.chipAll.setBackgroundResource(if (filter == "All") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipUpcoming.setBackgroundResource(if (filter == "Upcoming") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipCompleted.setBackgroundResource(if (filter == "Completed") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        applyFilters()
    }

    private fun applyFilters() {
        val now = System.currentTimeMillis()
        val filtered = when (currentFilter) {
            "Upcoming" -> allExams.filter { it.dateMillis > now }
            "Completed" -> allExams.filter { it.dateMillis <= now }
            else -> allExams
        }
        adapter.submitList(filtered)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
