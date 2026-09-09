package com.notestreak.canvas

import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF

enum class ToolType {
    PEN, PENCIL, MARKER, HIGHLIGHTER, BRUSH, ERASER, LASSO
}

data class Point(val x: Float, val y: Float)

data class Stroke(
    val points: MutableList<Point> = mutableListOf(),
    var tool: ToolType = ToolType.PEN,
    var color: Int = Color.WHITE,
    var width: Float = 5f,
    var opacity: Int = 255,
    @Transient var path: Path? = null,
    var isShape: Boolean = false,
    var shapeType: String? = null // "CIRCLE", "RECT", "LINE", "ARROW"
) {
    fun generatePath(): Path {
        val p = Path()
        if (points.isEmpty()) return p
        p.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            p.lineTo(points[i].x, points[i].y)
        }
        if (isShape && shapeType == "CIRCLE") {
            p.close()
        } else if (isShape && shapeType == "RECT") {
            p.close()
        }
        return p
    }

    fun getBounds(): RectF {
        val rect = RectF()
        if (path == null) path = generatePath()
        path?.computeBounds(rect, true)
        return rect
    }
}
