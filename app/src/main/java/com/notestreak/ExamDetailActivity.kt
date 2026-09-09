package com.notestreak

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.notestreak.databinding.ActivityExamDetailBinding

class ExamDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExamDetailBinding
    private var examId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        examId = intent.getLongExtra("EXTRA_EXAM_ID", 0L)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnEdit.setOnClickListener {
            val intent = Intent(this, ExamEditorActivity::class.java)
            intent.putExtra("EXTRA_EXAM_ID", examId)
            startActivity(intent)
        }
        binding.btnDelete.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Delete")
                .setMessage("Are you sure?")
                .setPositiveButton("Delete") { _, _ ->
                    val db = AppDatabase.getInstance(this).writableDatabase
                    db.execSQL("DELETE FROM exams WHERE id = ?", arrayOf(examId))
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        binding.btnSaveAnalysis.setOnClickListener {
            val db = AppDatabase.getInstance(this).writableDatabase
            val strengths = binding.etStrengths.text.toString()
            val weaknesses = binding.etWeaknesses.text.toString()
            db.execSQL("UPDATE exams SET strengths = ?, weaknesses = ? WHERE id = ?", arrayOf(strengths, weaknesses, examId))
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (examId > 0) loadExam()
    }

    private fun loadExam() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT subject, test_name, marks_obtained, total_marks, notes, strengths, weaknesses FROM exams WHERE id = ?", arrayOf(examId.toString()))
        if (cursor.moveToFirst()) {
            binding.tvSubject.text = cursor.getString(0)
            binding.tvTestName.text = cursor.getString(1)
            val marksObtained = cursor.getFloat(2)
            val totalMarks = cursor.getFloat(3)
            val notes = cursor.getString(4)
            binding.etStrengths.setText(cursor.getString(5))
            binding.etWeaknesses.setText(cursor.getString(6))

            binding.tvMarks.text = "$marksObtained / $totalMarks"
            
            val pct = if (totalMarks > 0) (marksObtained / totalMarks) * 100 else 0f
            binding.tvPercentage.text = String.format("%.1f%%", pct)

            val colorRes = when {
                pct >= 75f -> R.color.status_green
                pct >= 50f -> R.color.status_amber
                else -> R.color.status_red
            }
            binding.tvPercentage.setTextColor(getColor(colorRes))

            val analysis = when {
                pct >= 85f -> "Excellent performance!"
                pct >= 70f -> "Good performance! Focus on application-based questions."
                pct >= 50f -> "Average — needs more practice."
                else -> "Needs significant improvement."
            }
            binding.tvAnalysis.text = analysis
            binding.tvNotes.text = if (notes.isNullOrEmpty()) "No notes" else notes
        } else {
            finish()
        }
        cursor.close()
    }
}
