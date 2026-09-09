package com.notestreak

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.notestreak.databinding.ActivityMainBinding
import com.notestreak.fragments.AlarmsFragment
import com.notestreak.fragments.ExamsFragment
import com.notestreak.fragments.HomeFragment
import com.notestreak.fragments.NotesFragment
import com.notestreak.fragments.StreaksFragment

import com.notestreak.fragments.AiChatFragment

import com.google.android.material.bottomsheet.BottomSheetDialog
import android.widget.LinearLayout
import android.view.View

import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        checkCrash()

        setupCustomBottomNav()

        if (savedInstanceState == null) {
            selectNav(binding.navHome, binding.navIconHome, binding.navLabelHome)
            loadFragment(HomeFragment())
        }
        

        checkExactAlarmPermission()
        checkPermissions()
        checkOnboarding()
    }

    private fun checkOnboarding() {
        val prefs = getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        if (!prefs.contains("user_name")) {
            val dialogView = layoutInflater.inflate(R.layout.dialog_onboarding, null)
            val dialog = AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create()
            
            dialogView.findViewById<View>(R.id.btn_save).setOnClickListener {
                val name = dialogView.findViewById<android.widget.EditText>(R.id.et_name).text.toString().trim()
                val className = dialogView.findViewById<android.widget.EditText>(R.id.et_class).text.toString().trim()
                if (name.isNotEmpty() && className.isNotEmpty()) {
                    prefs.edit()
                        .putString("user_name", name)
                        .putString("user_class", className)
                        .apply()
                    dialog.dismiss()
                    
                    // Refresh Home Fragment if visible
                    val curr = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
                    if (curr is HomeFragment) {
                        loadFragment(HomeFragment())
                    }
                } else {
                    android.widget.Toast.makeText(this, "Please fill in all fields", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            dialog.show()
        }
    }


    private fun setupCustomBottomNav() {
        val navItems = listOf(
            Triple(binding.navHome, binding.navIconHome, binding.navLabelHome) to HomeFragment(),
            Triple(binding.navNotes, binding.navIconNotes, binding.navLabelNotes) to NotesFragment(),
            Triple(binding.navStreaks, binding.navIconStreaks, binding.navLabelStreaks) to StreaksFragment(),
            Triple(binding.navExams, binding.navIconExams, binding.navLabelExams) to ExamsFragment()
        )

        for ((views, fragment) in navItems) {
            views.first.setOnClickListener {
                resetNav()
                selectNav(views.first, views.second, views.third)
                loadFragment(fragment)
            }
        }

        binding.navAdd.setOnClickListener {
            showAddBottomSheet()
        }
    }

    private fun resetNav() {
        val colorInactive = ContextCompat.getColor(this, R.color.text_secondary)
        binding.navIconHome.setColorFilter(colorInactive)
        binding.navLabelHome.setTextColor(colorInactive)
        binding.navIconNotes.setColorFilter(colorInactive)
        binding.navLabelNotes.setTextColor(colorInactive)
        binding.navIconStreaks.setColorFilter(colorInactive)
        binding.navLabelStreaks.setTextColor(colorInactive)
        binding.navIconExams.setColorFilter(colorInactive)
        binding.navLabelExams.setTextColor(colorInactive)
    }

    private fun selectNav(layout: LinearLayout, icon: ImageView, label: TextView) {
        val colorActive = ContextCompat.getColor(this, R.color.violet_accent)
        icon.setColorFilter(colorActive)
        label.setTextColor(colorActive)
    }

    fun selectTab(tabId: String) {
        resetNav()
        when (tabId) {
            "HOME" -> { selectNav(binding.navHome, binding.navIconHome, binding.navLabelHome); loadFragment(HomeFragment()) }
            "NOTES" -> { selectNav(binding.navNotes, binding.navIconNotes, binding.navLabelNotes); loadFragment(NotesFragment()) }
            "STREAKS" -> { selectNav(binding.navStreaks, binding.navIconStreaks, binding.navLabelStreaks); loadFragment(StreaksFragment()) }
            "EXAMS" -> { selectNav(binding.navExams, binding.navIconExams, binding.navLabelExams); loadFragment(ExamsFragment()) }
        }
    }

    
    private fun showAddBottomSheet() {
        val bottomSheet = BottomSheetDialog(this, R.style.Theme_NoteStreak)
        val view = layoutInflater.inflate(R.layout.layout_add_new_sheet, null)
        bottomSheet.setContentView(view)

        view.findViewById<View>(R.id.btn_close).setOnClickListener { bottomSheet.dismiss() }
        
        view.findViewById<LinearLayout>(R.id.btn_new_ai).setOnClickListener {
            bottomSheet.dismiss()
            loadFragment(AiChatFragment())
            // Deselect visually since AI is not in the nav
        }
        view.findViewById<LinearLayout>(R.id.btn_new_note).setOnClickListener {
            bottomSheet.dismiss()
            startActivity(Intent(this, NoteEditorActivity::class.java))
        }
        view.findViewById<LinearLayout>(R.id.btn_new_canvas).setOnClickListener {
            bottomSheet.dismiss()
            startActivity(Intent(this, CanvasEditorActivity::class.java))
        }
        view.findViewById<LinearLayout>(R.id.btn_new_alarm).setOnClickListener {
            bottomSheet.dismiss()
            startActivity(Intent(this, AlarmEditorActivity::class.java))
        }
        view.findViewById<LinearLayout>(R.id.btn_new_streak).setOnClickListener {
            bottomSheet.dismiss()
            selectTab("STREAKS")
        }
        view.findViewById<LinearLayout>(R.id.btn_new_exam).setOnClickListener {
            bottomSheet.dismiss()
            startActivity(Intent(this, ExamEditorActivity::class.java))
        }

        bottomSheet.show()
    }

    private fun checkPermissions() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }

    private fun checkCrash() {
        val prefs = getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
        val trace = prefs.getString("crash_stack_trace", null)
        if (trace != null) {
            AlertDialog.Builder(this)
                .setTitle("App Crashed Previously")
                .setMessage(trace)
                .setPositiveButton("Close") { _, _ ->
                    prefs.edit().remove("crash_stack_trace").apply()
                }
                .show()
        }
    }
    
    private fun checkExactAlarmPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                AlertDialog.Builder(this)
                    .setTitle("Permission Required")
                    .setMessage("NoteStreak needs permission to schedule exact alarms for reminders.")
                    .setPositiveButton("Grant") { _, _ ->
                        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    }
                    .setNegativeButton("Later", null)
                    .show()
            }
        }
    }
}
