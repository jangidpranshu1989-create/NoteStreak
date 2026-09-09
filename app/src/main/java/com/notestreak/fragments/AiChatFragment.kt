package com.notestreak.fragments

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.notestreak.R
import com.notestreak.VoiceRecordService
import com.notestreak.GroqApiClient
import com.notestreak.databinding.FragmentAiChatBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class AiChatFragment : Fragment() {

    private var _binding: FragmentAiChatBinding? = null
    private val binding get() = _binding!!
    
    companion object {
        val uiMessages = mutableListOf<String>()
    }
    
    private val requestRecordAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                toggleVoiceRecording()
            } else {
                Toast.makeText(requireContext(), "Microphone permission is required for voice notes.", Toast.LENGTH_LONG).show()
            }
        }

    private var typingIndicator: View? = null
    private val typingHandler = Handler(Looper.getMainLooper())
    private val typingDotsVisibility = AtomicInteger(0)
    
    private fun startTypingAnimation() {
        typingHandler.removeCallbacks(typingRunnable)
        typingDotsVisibility.set(0)
        typingHandler.postDelayed(typingRunnable, 500)
    }
    
    private val typingRunnable = Runnable {
        val dots = typingDotsVisibility.getAndIncrement() % 4
        typingIndicator?.let { indicator ->
            val d1 = indicator.findViewById<TextView>(R.id.typing_dot_1)
            val d2 = indicator.findViewById<TextView>(R.id.typing_dot_2)
            val d3 = indicator.findViewById<TextView>(R.id.typing_dot_3)
            if (d1 != null && d2 != null && d3 != null) {
                when (dots) {
                    0 -> { d1.text = "."; d2.text = ""; d3.text = "" }
                    1 -> { d1.text = ".."; d2.text = "."; d3.text = "" }
                    2 -> { d1.text = "..."; d2.text = ""; d3.text = "" }
                    3 -> { d1.text = ""; d2.text = "..."; d3.text = "" }
                }
            }
        }
        startTypingAnimation()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAiChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        binding.chatContainer.removeAllViews()
        if (uiMessages.isEmpty()) {
            appendChat("AI: Hello! I am your NoteStreak AI Agent powered by Groq.\nI have full access to your app. I can set alarms for you silently in the background, take notes, and tell you what's scheduled.", save = true)
        } else {
            uiMessages.forEach { appendChat(it, save = false) }
        }

        updateMicIcon()

        binding.btnSend.setOnClickListener {
            val userText = binding.etInput.text.toString().trim()
            if (userText.isNotEmpty()) {
                appendChat("You: $userText", save = true)
                binding.etInput.text.clear()
                handleUserCommand(userText)
            }
        }


        binding.btnVoice.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                toggleVoiceRecording()
            } else {
                requestRecordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        binding.root.findViewById<View>(R.id.btn_history)?.setOnClickListener {
            val historyStr = GroqApiClient.chatHistory.toString()
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Chat History")
                .setMessage(if (historyStr.length > 2) "History saved in memory." else "No history yet.")
                .setPositiveButton("Clear") { _, _ ->
                    GroqApiClient.resetChatHistory()
                    uiMessages.clear()
                    binding.chatContainer.removeAllViews()
                    appendChat("AI: Memory cleared. How can I help you?", save = true)
                }
                .setNegativeButton("Close", null)
                .show()
        }


        // Initialize typing indicator
        
        
        
        typingIndicator = layoutInflater.inflate(R.layout.item_chat_typing, binding.chatContainer, false)
        binding.chatContainer.addView(typingIndicator)
        binding.scrollView.post { binding.scrollView.fullScroll(View.FOCUS_DOWN) }
    }
    
    private fun addTypingIndicator() {
        if (_binding == null || context == null) return
        if (typingIndicator == null) {
            typingIndicator = layoutInflater.inflate(R.layout.item_chat_typing, binding.chatContainer, false)
            binding.chatContainer.addView(typingIndicator)
            startTypingAnimation()
            binding.scrollView.post { binding.scrollView.fullScroll(View.FOCUS_DOWN) }
        }
    }
    
    private fun removeTypingIndicator() {
        if (_binding == null) return
        typingHandler.removeCallbacks(typingRunnable)
        typingIndicator?.let {
            binding.chatContainer.removeView(it)
            typingIndicator = null
        }
    }
    
    private fun appendChat(message: String, save: Boolean = true) {
        if (_binding == null || context == null) return
        
        if (save) uiMessages.add(message)
        
        val isUser = message.startsWith("You:")
        val isSystem = message.startsWith("System:")
        var cleanMessage = message.replaceFirst("You:", "").replaceFirst("AI:", "").replaceFirst("System:", "").trim()
        if (isSystem) cleanMessage = "System Notification:\n$cleanMessage"
        
        val inflater = LayoutInflater.from(requireContext())
        val layoutRes = if (isUser) R.layout.item_chat_user else R.layout.item_chat_ai
        
        val messageView = inflater.inflate(layoutRes, binding.chatContainer, false)
        
        if (isUser) {
            val tvText = messageView.findViewById<TextView>(R.id.tv_text)
            tvText.text = cleanMessage
        } else {
            val markdownView = messageView.findViewById<com.notestreak.MarkdownMathView>(R.id.markdown_view)
            markdownView.setMarkdown(cleanMessage)
            
            val btnCopy = messageView.findViewById<View>(R.id.btn_copy)
            btnCopy?.setOnClickListener {
                val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("AI Message", cleanMessage)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(requireContext(), "Copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        }
        
        binding.chatContainer.addView(messageView)
        
        binding.scrollView.post {
            binding.scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun toggleVoiceRecording() {
        if (!VoiceRecordService.isRecording) {
            val intent = Intent(requireContext(), VoiceRecordService::class.java).apply { action = VoiceRecordService.ACTION_START }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                requireContext().startForegroundService(intent)
            } else {
                requireContext().startService(intent)
            }
            binding.btnVoice.postDelayed({ updateMicIcon() }, 500)
            Toast.makeText(requireContext(), "Voice note recording started in background...", Toast.LENGTH_SHORT).show()
            appendChat("System: Started background voice recording. You can turn off your screen.")
        } else {
            val intent = Intent(requireContext(), VoiceRecordService::class.java).apply { action = VoiceRecordService.ACTION_STOP }
            requireContext().startService(intent)
            binding.btnVoice.postDelayed({ updateMicIcon() }, 500)
            Toast.makeText(requireContext(), "Voice note recording stopped.", Toast.LENGTH_SHORT).show()
            appendChat("System: Stopped recording. AI is transcribing via Groq Whisper...")
            
            binding.btnVoice.postDelayed({
                val file = VoiceRecordService.currentOutputFile
                if (file != null && file.exists()) {
                    GroqApiClient.transcribeAudio(file) { text ->
                        activity?.runOnUiThread {
                            if (!isAdded || _binding == null) return@runOnUiThread
                            if (text != null && !text.startsWith("Error:")) {
                                appendChat("AI Transcription:\n\"$text\"\n\nProcessing command...")
                                handleUserCommand(text) // Treat voice transcription like a text command
                            } else {
                                appendChat("System: Transcription failed. ${text ?: ""}")
                            }
                        }
                    }
                } else {
                    appendChat("System: Audio file not found.")
                }
            }, 1000)
        }
    }

    private fun updateMicIcon() {
        if (_binding == null) return
        if (VoiceRecordService.isRecording) {
            binding.btnVoice.setColorFilter(requireContext().getColor(R.color.status_red))
        } else {
            binding.btnVoice.setColorFilter(requireContext().getColor(R.color.text_secondary))
        }
    }

    
    private fun handleUserCommand(command: String) {
        addTypingIndicator()
        val prefs = requireContext().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        val name = prefs.getString("user_name", "Student")
        val className = prefs.getString("user_class", "")
        
        val systemPrompt = """You are NoteStreak AI, an advanced, highly intelligent agent like Apple Siri but specialized for students.
The user's name is $name and they are studying/working on: $className.
Address them by name and tailor advice to their goals.
If they ask to perform an action, output EXACTLY this JSON format (and no other text):
1. Alarm: {"action":"set_alarm", "time":"14:00", "title":"Math"}
2. Note: {"action":"create_note", "title":"Title", "content":"Content"}
3. Exam/Test Score: {"action":"add_exam", "subject":"Science", "test_name":"Test", "marks_obtained":75.8, "total_marks":100}
If just chatting, be helpful, concise, and smart. Do not include markdown JSON blocks if you are outputting the JSON action, just the raw JSON."""
            
        GroqApiClient.chat(systemPrompt, command) { response ->
            activity?.runOnUiThread {
                if (!isAdded || _binding == null) return@runOnUiThread
                removeTypingIndicator()
                if (response != null) {
                    try {
                        val jsonStart = response.indexOf("{")
                        val jsonEnd = response.lastIndexOf("}")
                        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
                            val jsonString = response.substring(jsonStart, jsonEnd + 1)
                            val json = org.json.JSONObject(jsonString)
                            val action = json.optString("action")
                            val db = com.notestreak.AppDatabase.getInstance(requireContext()).writableDatabase
                            val now = System.currentTimeMillis()
                            
                            if (action == "set_alarm") {
                                val time = json.optString("time", "12:00")
                                val title = json.optString("title", "Alarm")
                                
                                val stmt = db.compileStatement("INSERT INTO alarms (time_string, label, is_active, days_of_week) VALUES (?, ?, 1, '1111111')")
                                stmt.bindString(1, time)
                                stmt.bindString(2, title)
                                val id = stmt.executeInsert()
                                
                                try {
                                    val parts = time.split(":")
                                    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 12
                                    val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                    val am = requireContext().getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
                                    val i = Intent(requireContext(), com.notestreak.AlarmReceiver::class.java).apply {
                                        this.action = "com.notestreak.ALARM_TRIGGERED"
                                        putExtra("EXTRA_TYPE", "ALARM")
                                        putExtra("EXTRA_ID", id)
                                        putExtra("EXTRA_TITLE", title)
                                        putExtra("EXTRA_TEXT", "It's time!")
                                    }
                                    val pi = PendingIntent.getBroadcast(requireContext(), (2000 + id).toInt(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                                    val cal = java.util.Calendar.getInstance().apply {
                                        set(java.util.Calendar.HOUR_OF_DAY, hour)
                                        set(java.util.Calendar.MINUTE, min)
                                        set(java.util.Calendar.SECOND, 0)
                                    }
                                    if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                                
                                val cursor = db.rawQuery("SELECT id FROM alarms WHERE id = ?", arrayOf(id.toString()))
                                if (cursor.moveToFirst()) {
                                    appendChat("AI: I have set the alarm '$title' for $time. ✅")
                                } else {
                                    appendChat("System Error: Failed to save alarm to database.")
                                }
                                cursor.close()
                                return@runOnUiThread
                            } else if (action == "create_note") {
                                val title = json.optString("title", "Untitled")
                                val noteContent = json.optString("content", "")
                                
                                val stmt = db.compileStatement("INSERT INTO notes (title, content, updated_at) VALUES (?, ?, ?)")
                                stmt.bindString(1, title)
                                stmt.bindString(2, noteContent)
                                stmt.bindLong(3, now)
                                val id = stmt.executeInsert()
                                
                                val cursor = db.rawQuery("SELECT id FROM notes WHERE id = ?", arrayOf(id.toString()))
                                if (cursor.moveToFirst()) {
                                    appendChat("AI: I have saved the note titled '$title'. 📝")
                                } else {
                                    appendChat("System Error: Failed to save note to database.")
                                }
                                cursor.close()
                                return@runOnUiThread
                            } else if (action == "add_exam") {
                                val subject = json.optString("subject", "General")
                                val testName = json.optString("test_name", "Exam")
                                val marks = json.optDouble("marks_obtained", 0.0)
                                val total = json.optDouble("total_marks", 100.0)
                                
                                val stmt = db.compileStatement("INSERT INTO exams (subject, test_name, date_millis, marks_obtained, total_marks) VALUES (?, ?, ?, ?, ?)")
                                stmt.bindString(1, subject)
                                stmt.bindString(2, testName)
                                stmt.bindLong(3, now)
                                stmt.bindDouble(4, marks)
                                stmt.bindDouble(5, total)
                                val id = stmt.executeInsert()
                                
                                val cursor = db.rawQuery("SELECT id FROM exams WHERE id = ?", arrayOf(id.toString()))
                                if (cursor.moveToFirst()) {
                                    appendChat("AI: Awesome! I've logged your score of $marks/$total for $subject. Keep up the great work! 🎓")
                                } else {
                                    appendChat("System Error: Failed to save exam to database.")
                                }
                                cursor.close()
                                return@runOnUiThread
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    appendChat("AI: $response")
                } else {
                    appendChat("System: Failed to get response.")
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        typingHandler.removeCallbacks(typingRunnable)
        typingIndicator?.let {
            _binding?.chatContainer?.removeView(it)
            typingIndicator = null
        }
        _binding = null
    }
}