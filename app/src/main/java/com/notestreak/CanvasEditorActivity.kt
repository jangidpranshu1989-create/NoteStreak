package com.notestreak

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.notestreak.canvas.CanvasView
import com.notestreak.canvas.Stroke
import com.notestreak.canvas.ToolType
import com.notestreak.databinding.ActivityCanvasEditorBinding

class CanvasEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCanvasEditorBinding
    private var noteId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCanvasEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        noteId = intent.getLongExtra("EXTRA_NOTE_ID", 0L)
        if (noteId > 0) {
            loadCanvas()
        }

        setupToolbar()
        
        binding.canvasView.onLassoComplete = { bounds ->
            handleLassoSelection(bounds)
        }
    }
    
    private fun loadCanvas() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT canvas_data FROM notes WHERE id = ?", arrayOf(noteId.toString()))
        if (cursor.moveToFirst()) {
            val json = cursor.getString(0)
            if (!json.isNullOrEmpty()) {
                try {
                    val type = object : TypeToken<List<Stroke>>() {}.type
                    val strokes: List<Stroke> = Gson().fromJson(json, type)
                    binding.canvasView.setStrokes(strokes)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        cursor.close()
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnUndo.setOnClickListener { binding.canvasView.undo() }
        binding.btnRedo.setOnClickListener { binding.canvasView.redo() }
        
        binding.btnSave.setOnClickListener {
            saveCanvas()
            Toast.makeText(this, "Canvas Saved", Toast.LENGTH_SHORT).show()
            finish()
        }

        val tools = listOf(
            binding.btnToolPen to ToolType.PEN,
            binding.btnToolPencil to ToolType.PENCIL,
            binding.btnToolMarker to ToolType.MARKER,
            binding.btnToolHighlighter to ToolType.HIGHLIGHTER,
            binding.btnToolEraser to ToolType.ERASER,
            binding.btnToolLasso to ToolType.LASSO
        )

        tools.forEach { (btn, type) ->
            btn.setOnClickListener {
                binding.canvasView.currentTool = type
                
                // Set appropriate widths
                when (type) {
                    ToolType.PEN -> binding.canvasView.currentWidth = 5f
                    ToolType.PENCIL -> binding.canvasView.currentWidth = 2f
                    ToolType.MARKER -> binding.canvasView.currentWidth = 16f
                    ToolType.HIGHLIGHTER -> binding.canvasView.currentWidth = 24f
                    else -> {}
                }

                // Update UI
                tools.forEach { (b, _) ->
                    b.setBackgroundResource(if (b == btn) R.drawable.bg_circle else 0)
                    b.backgroundTintList = if (b == btn) getColorStateList(R.color.violet_accent) else null
                    b.imageTintList = getColorStateList(if (b == btn) R.color.text_primary else R.color.text_secondary)
                }
            }
        }
        
        val colors = listOf(
            binding.colorWhite to Color.parseColor("#FFFFFF"),
            binding.colorRed to Color.parseColor("#FF5252"),
            binding.colorBlue to Color.parseColor("#448AFF"),
            binding.colorGreen to Color.parseColor("#69F0AE"),
            binding.colorYellow to Color.parseColor("#FFD740"),
            binding.colorViolet to getColor(R.color.violet_accent)
        )
        
        colors.forEach { (view, color) ->
            view.setOnClickListener {
                binding.canvasView.currentColor = color
                // Visual selection could be added here by scaling the view
                colors.forEach { (v, _) ->
                    v.scaleX = if (v == view) 1.2f else 1.0f
                    v.scaleY = if (v == view) 1.2f else 1.0f
                }
            }
        }
    }
    
    private fun saveCanvas() {
        val strokes = binding.canvasView.getStrokes()
        val json = Gson().toJson(strokes)
        val now = System.currentTimeMillis()
        
        val db = AppDatabase.getInstance(this).writableDatabase
        if (noteId == 0L) {
            val stmt = db.compileStatement("INSERT INTO notes (title, content, subject, updated_at, reminder_time, is_canvas, canvas_data) VALUES (?, ?, ?, ?, 0, 1, ?)")
            stmt.bindString(1, "Canvas Note")
            stmt.bindString(2, "Canvas Document")
            stmt.bindString(3, "Drawing")
            stmt.bindLong(4, now)
            stmt.bindString(5, json)
            noteId = stmt.executeInsert()
        } else {
            val stmt = db.compileStatement("UPDATE notes SET canvas_data = ?, updated_at = ? WHERE id = ?")
            stmt.bindString(1, json)
            stmt.bindLong(2, now)
            stmt.bindLong(3, noteId)
            stmt.executeUpdateDelete()
        }
    }

    private fun handleLassoSelection(bounds: RectF) {
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        
        val bitmap = Bitmap.createBitmap(binding.canvasView.width, binding.canvasView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        
        // 1. Fill with the dark background explicitly so it isn't transparent
        canvas.drawColor(Color.parseColor("#05050A"))
        // 2. Draw the strokes
        binding.canvasView.draw(canvas)
        
        // 3. Invert the colors for OCR/Vision (White background, Black strokes)
        val invertedBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val invCanvas = Canvas(invertedBitmap)
        val paint = Paint()
        val matrix = android.graphics.ColorMatrix()
        matrix.set(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        ))
        paint.colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
        invCanvas.drawBitmap(bitmap, 0f, 0f, paint)
        
        val safeLeft = Math.max(0, bounds.left.toInt())
        val safeTop = Math.max(0, bounds.top.toInt())
        val safeWidth = Math.min(invertedBitmap.width - safeLeft, bounds.width().toInt())
        val safeHeight = Math.min(invertedBitmap.height - safeTop, bounds.height().toInt())
        
        if (safeWidth <= 0 || safeHeight <= 0) return
        
        var croppedBitmap = Bitmap.createBitmap(invertedBitmap, safeLeft, safeTop, safeWidth, safeHeight)
        
        // Scale down to prevent HTTP 413 Payload Too Large or slow network issues
        val maxDim = 800f
        val width = croppedBitmap.width
        val height = croppedBitmap.height
        if (width > maxDim || height > maxDim) {
            val ratio = Math.min(maxDim / width, maxDim / height)
            croppedBitmap = Bitmap.createScaledBitmap(croppedBitmap, (width * ratio).toInt(), (height * ratio).toInt(), true)
        }

        // Encode to base64
        val outputStream = java.io.ByteArrayOutputStream()
        croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        val base64Image = android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)
        
        // Show BottomSheet natively
        val bottomSheet = BottomSheetDialog(this, R.style.Theme_NoteStreak)
        val sheetView = layoutInflater.inflate(R.layout.layout_ask_ai_sheet, null)
        bottomSheet.setContentView(sheetView)
        
        val tvDetected = sheetView.findViewById<EditText>(R.id.et_detected_text)
        val etPrompt = sheetView.findViewById<EditText>(R.id.et_ai_prompt)
        val btnAskAi = sheetView.findViewById<MaterialButton>(R.id.btn_ask_ai)
        
        tvDetected.setText("Analyzing handwriting visually...")
        tvDetected.isEnabled = false // Wait for result
        bottomSheet.show()
        
        val prompt = """
            Look at this handwritten crop. 
            1. If it's a math equation or expression, solve it. Show the cleaned equation and the final answer.
            2. If it's text, transcribe it accurately and summarize it.
            3. If it's completely illegible scribbles, reply EXACTLY with "Sir, please write clearly."
        """.trimIndent()

        var aiResultText = ""

        GroqApiClient.visionChat(prompt, base64Image) { response ->
            runOnUiThread {
                if (response != null && !response.startsWith("Error:")) {
                    aiResultText = response
                    tvDetected.setText(response)
                    tvDetected.isEnabled = true
                } else {
                    // Fallback to ML Kit OCR
                    val image = InputImage.fromBitmap(croppedBitmap, 0)
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    recognizer.process(image)
                        .addOnSuccessListener { visionText ->
                            val detectedText = visionText.text
                            if (detectedText.isNotBlank()) {
                                aiResultText = detectedText
                                tvDetected.setText("OCR Fallback:\n$detectedText")
                                tvDetected.isEnabled = true
                            } else {
                                tvDetected.setText("Vision API Error: $response\nOCR found no text.")
                            }
                        }
                        .addOnFailureListener {
                            tvDetected.setText("Vision AI Failed: $response")
                        }
                }
            }
        }
        
        btnAskAi.setOnClickListener {
            val userFollowUp = etPrompt.text.toString().trim()
            val finalPrompt = "Context from Canvas:\n$aiResultText\n\nMy question:\n$userFollowUp"
            bottomSheet.dismiss()
            
            val intent = Intent(this@CanvasEditorActivity, NoteEditorActivity::class.java)
            intent.putExtra("EXTRA_INITIAL_AI_PROMPT", finalPrompt)
            startActivity(intent)
        }
    }

}
