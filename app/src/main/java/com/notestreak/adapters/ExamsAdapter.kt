package com.notestreak.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.R
import com.notestreak.databinding.ItemExamBinding
import com.notestreak.models.Exam
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExamsAdapter(
    private val onClick: (Exam) -> Unit
) : RecyclerView.Adapter<ExamsAdapter.ExamViewHolder>() {

    private var exams = listOf<Exam>()
    private val dateFormat = SimpleDateFormat("MMM dd", Locale.getDefault())

    fun submitList(newList: List<Exam>) {
        exams = newList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ExamViewHolder {
        val binding = ItemExamBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ExamViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ExamViewHolder, position: Int) {
        holder.bind(exams[position])
    }

    override fun getItemCount() = exams.size

    inner class ExamViewHolder(private val binding: ItemExamBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(exam: Exam) {
            binding.tvSubject.text = exam.subject
            val dateStr = dateFormat.format(Date(exam.dateMillis))
            binding.tvTestName.text = exam.testName + " • " + dateStr
            binding.tvMarks.text = exam.marksObtained.toString() + " / " + exam.totalMarks.toString()
            
            val pct = exam.percentage
            binding.tvPercentage.text = String.format("%.1f%%", pct)
            
            val colorRes = when {
                pct >= 75f -> R.color.green_grade
                pct >= 50f -> R.color.amber_grade
                else -> R.color.red_grade
            }
            binding.tvPercentage.setTextColor(ContextCompat.getColor(binding.root.context, colorRes))
            
            binding.root.setOnClickListener { onClick(exam) }
        }
    }
}
