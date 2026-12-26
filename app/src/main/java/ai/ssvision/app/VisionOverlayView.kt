package ai.ssvision.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

class VisionOverlayView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(72, 235, 190); style = Paint.Style.STROKE
        strokeWidth = 3.5f * resources.displayMetrics.density
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 8, 20, 28); style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 12f * resources.displayMetrics.scaledDensity
    }
    private var detections: List<VisionDetection> = emptyList()

    fun setDetections(items: List<VisionDetection>) { detections = items; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        detections.forEach { item ->
            if (item.frameWidth <= 0 || item.frameHeight <= 0) return@forEach
            val scale = max(width.toFloat() / item.frameWidth, height.toFloat() / item.frameHeight)
            val offsetX = (width - item.frameWidth * scale) / 2f
            val offsetY = (height - item.frameHeight * scale) / 2f
            val rect = RectF(
                item.bounds.left * scale + offsetX, item.bounds.top * scale + offsetY,
                item.bounds.right * scale + offsetX, item.bounds.bottom * scale + offsetY
            )
            rect.left = rect.left.coerceIn(0f, width.toFloat())
            rect.right = rect.right.coerceIn(0f, width.toFloat())
            rect.top = rect.top.coerceIn(0f, height.toFloat())
            rect.bottom = rect.bottom.coerceIn(0f, height.toFloat())
            if (rect.width() < 2f || rect.height() < 2f) return@forEach
            canvas.drawRoundRect(rect, 8f, 8f, boxPaint)
            val confidence = item.confidence?.let { " " + (it * 100).toInt() + "%" }.orEmpty()
            val id = item.trackingId?.let { "  ID " + it }.orEmpty()
            val label = item.label + confidence + id
            val pad = 7f * resources.displayMetrics.density
            val labelWidth = textPaint.measureText(label) + pad * 2
            val labelHeight = textPaint.textSize + pad * 1.5f
            val left = rect.left.coerceIn(0f, max(0f, width - labelWidth))
            val top = if (rect.top - labelHeight >= 0f) rect.top - labelHeight else rect.top
            canvas.drawRoundRect(left, top, left + labelWidth, top + labelHeight, 6f, 6f, backgroundPaint)
            canvas.drawText(label, left + pad, top + labelHeight - pad * 0.55f, textPaint)
        }
    }
}
