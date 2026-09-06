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

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        checkCrash()

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_notes -> NotesFragment()
                R.id.nav_alarms -> AlarmsFragment()
                R.id.nav_streaks -> StreaksFragment()
                R.id.nav_exams -> ExamsFragment()
                else -> HomeFragment()
            }
            loadFragment(fragment)
            true
        }

        if (savedInstanceState == null) {
            binding.bottomNavigation.selectedItemId = R.id.nav_home
        }
        
        checkExactAlarmPermission()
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
