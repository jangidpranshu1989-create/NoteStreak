package com.notestreak.canvas

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class CanvasView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var currentTool = ToolType.PEN
    var currentColor = Color.WHITE
    var currentWidth = 8f
    var currentOpacity = 255

    private val strokes = mutableListOf<Stroke>()
    private val undoneStrokes = mutableListOf<Stroke>()

    private var currentStroke: Stroke? = null

    // Drawing paints
    private val paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val markerPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.BEVEL
        strokeCap = Paint.Cap.SQUARE
    }

    private val pencilPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val highlighterPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.BEVEL
        strokeCap = Paint.Cap.SQUARE
    }

    private val lassoPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        color = Color.parseColor("#8B6CFF")
        strokeWidth = 3f
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    // Hold-to-shape variables
    private val shapeHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastX = 0f
    private var lastY = 0f
    private var isShapeConverted = false

    private val shapeRunnable = Runnable {
        if (!isShapeConverted && currentStroke != null && currentTool != ToolType.ERASER && currentTool != ToolType.LASSO) {
            convertToShape(currentStroke!!)
        }
    }

    var onLassoComplete: ((RectF) -> Unit)? = null

    private val gridPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        color = Color.parseColor("#151520")
        strokeWidth = 2f
    }

    // Zoom & Pan
    private var scaleFactor = 1.0f
    private var translateX = 0f
    private var translateY = 0f
    
    private val scaleListener = object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {
            scaleFactor *= detector.scaleFactor
            scaleFactor = Math.max(0.1f, Math.min(scaleFactor, 10.0f))
            invalidate()
            return true
        }
    }
    private val scaleDetector = android.view.ScaleGestureDetector(context, scaleListener)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        canvas.save()
        canvas.translate(translateX, translateY)
        canvas.scale(scaleFactor, scaleFactor)
        
        // Draw Grid
        val gridSize = 100f
        var x = -2000f
        while (x < width + 2000f) {
            canvas.drawLine(x, -2000f, x, height.toFloat() + 2000f, gridPaint)
            x += gridSize
        }
        var y = -2000f
        while (y < height + 2000f) {
            canvas.drawLine(-2000f, y, width.toFloat() + 2000f, y, gridPaint)
            y += gridSize
        }
        
        for (stroke in strokes) {
            drawStroke(canvas, stroke)
        }
        currentStroke?.let { drawStroke(canvas, it) }
        
        canvas.restore()
    }
    

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        val p = when (stroke.tool) {
            ToolType.HIGHLIGHTER -> highlighterPaint
            ToolType.LASSO -> lassoPaint
            ToolType.MARKER -> markerPaint
            ToolType.PENCIL -> pencilPaint
            else -> paint
        }
        p.color = stroke.color
        p.alpha = stroke.opacity
        p.strokeWidth = stroke.width
        
        if (stroke.tool == ToolType.ERASER) return 
        
        if (stroke.path == null) {
            stroke.path = stroke.generatePath()
        }
        canvas.drawPath(stroke.path!!, p)
    }

    private var lastTouchX = 0f
    private var lastTouchY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        
        if (event.pointerCount > 1) {
            // Panning
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    lastTouchX = event.getX(0)
                    lastTouchY = event.getY(0)
                    currentStroke = null // Cancel current draw
                }
                MotionEvent.ACTION_MOVE -> {
                    val x = event.getX(0)
                    val y = event.getY(0)
                    val dx = x - lastTouchX
                    val dy = y - lastTouchY
                    translateX += dx
                    translateY += dy
                    lastTouchX = x
                    lastTouchY = y
                    invalidate()
                }
            }
            return true
        }
        
        // Transform coordinates for drawing
        val x = (event.x - translateX) / scaleFactor
        val y = (event.y - translateY) / scaleFactor

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isShapeConverted = false
                undoneStrokes.clear()
                currentStroke = Stroke(
                    tool = currentTool,
                    color = if (currentTool == ToolType.LASSO) Color.parseColor("#8B6CFF") else currentColor,
                    width = currentWidth / scaleFactor, // keep visual width consistent or let it zoom
                    opacity = if (currentTool == ToolType.HIGHLIGHTER) 100 else currentOpacity
                )
                currentStroke?.points?.add(Point(x, y))
                currentStroke?.path = Path().apply { moveTo(x, y) }
                
                lastX = x
                lastY = y
                
                if (currentTool != ToolType.ERASER && currentTool != ToolType.LASSO) {
                    shapeHandler.postDelayed(shapeRunnable, 600)
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(x - lastX)
                val dy = abs(y - lastY)
                if (dx > 2/scaleFactor || dy > 2/scaleFactor) { 
                    if (currentTool == ToolType.ERASER) {
                        eraseIntersecting(x, y)
                    } else if (!isShapeConverted) {
                        currentStroke?.points?.add(Point(x, y))
                        currentStroke?.path?.lineTo(x, y)
                        
                        shapeHandler.removeCallbacks(shapeRunnable)
                        shapeHandler.postDelayed(shapeRunnable, 600)
                    }
                    lastX = x
                    lastY = y
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                shapeHandler.removeCallbacks(shapeRunnable)
                if (currentTool == ToolType.LASSO) {
                    val bounds = currentStroke?.getBounds()
                    currentStroke = null 
                    invalidate()
                    
                    if (bounds != null) {
                        post {
                            // Convert bounds to screen space for bitmap cropping logic in Activity
                            // Activity is creating bitmap of the WHOLE view though, so bounds MUST be in screen space.
                            val screenBounds = RectF(
                                bounds.left * scaleFactor + translateX,
                                bounds.top * scaleFactor + translateY,
                                bounds.right * scaleFactor + translateX,
                                bounds.bottom * scaleFactor + translateY
                            )
                            onLassoComplete?.invoke(screenBounds)
                        }
                    }
                } else if (currentTool != ToolType.ERASER) {
                    currentStroke?.let { strokes.add(it) }
                    currentStroke = null
                    invalidate()
                } else {
                    currentStroke = null
                    invalidate()
                }
            }
        }
        return true
    }

    private fun eraseIntersecting(x: Float, y: Float) {
        val eraseRect = RectF(x - 20f, y - 20f, x + 20f, y + 20f)
        val iterator = strokes.iterator()
        var erased = false
        while (iterator.hasNext()) {
            val stroke = iterator.next()
            val bounds = stroke.getBounds()
            if (RectF.intersects(eraseRect, bounds)) {
                // Rough bounding box intersection is usually good enough for fast stroke eraser
                iterator.remove()
                erased = true
            }
        }
        if (erased) invalidate()
    }

    private fun convertToShape(stroke: Stroke) {
        if (stroke.points.size < 10) return
        val bounds = stroke.getBounds()
        val w = bounds.width()
        val h = bounds.height()
        
        val start = stroke.points.first()
        val end = stroke.points.last()
        val isClosed = hypot(start.x - end.x, start.y - end.y) < max(w, h) * 0.3f
        
        stroke.path = Path()
        
        if (isClosed) {
            val aspect = w / h
            if (aspect > 0.8f && aspect < 1.2f) {
                // Circle
                stroke.path?.addOval(bounds, Path.Direction.CW)
                stroke.isShape = true
                stroke.shapeType = "CIRCLE"
            } else {
                // Rectangle
                stroke.path?.addRect(bounds, Path.Direction.CW)
                stroke.isShape = true
                stroke.shapeType = "RECT"
            }
        } else {
            // Line
            stroke.path?.moveTo(start.x, start.y)
            stroke.path?.lineTo(end.x, end.y)
            stroke.points.clear()
            stroke.points.add(start)
            stroke.points.add(end)
            stroke.isShape = true
            stroke.shapeType = "LINE"
        }
        
        isShapeConverted = true
        invalidate()
    }

    fun undo() {
        if (strokes.isNotEmpty()) {
            undoneStrokes.add(strokes.removeLast())
            invalidate()
        }
    }

    fun redo() {
        if (undoneStrokes.isNotEmpty()) {
            strokes.add(undoneStrokes.removeLast())
            invalidate()
        }
    }

    fun clear() {
        strokes.clear()
        undoneStrokes.clear()
        invalidate()
    }

    fun getStrokes() = strokes.toList()
    
    fun setStrokes(newStrokes: List<Stroke>) {
        strokes.clear()
        strokes.addAll(newStrokes)
        invalidate()
    }
}
