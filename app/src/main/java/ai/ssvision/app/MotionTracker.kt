package ai.ssvision.app

import kotlin.math.abs
import kotlin.math.hypot

data class MotionReport(
    val trackingId: Int?,
    val direction: String,
    val pixelSpeedPerSecond: Float?
)

/**
 * Estimates image-plane motion only. Pixel speed is not real-world speed.
 * Metric speed requires camera calibration and a known scene reference.
 */
class MotionTracker {
    private data class Previous(val x: Float, val y: Float, val timeMs: Long)
    private val previousById = mutableMapOf<Int, Previous>()

    @Synchronized
    fun update(detections: List<VisionDetection>, nowMs: Long): List<MotionReport> {
        val activeIds = detections.mapNotNull { it.trackingId }.toSet()
        previousById.keys.retainAll(activeIds)

        return detections.map { detection ->
            val id = detection.trackingId
            if (id == null) {
                MotionReport(null, "Tracking unavailable", null)
            } else {
                val centerX = (detection.bounds.left + detection.bounds.right) / 2f
                val centerY = (detection.bounds.top + detection.bounds.bottom) / 2f
                val previous = previousById.put(id, Previous(centerX, centerY, nowMs))
                if (previous == null) {
                    MotionReport(id, "Establishing track", null)
                } else {
                    val elapsedMs = (nowMs - previous.timeMs).coerceAtLeast(1L)
                    val dx = centerX - previous.x
                    val dy = centerY - previous.y
                    val distance = hypot(dx, dy)
                    val speed = distance * 1000f / elapsedMs
                    val direction = when {
                        distance < 3f -> "Nearly stationary"
                        abs(dx) > abs(dy) && dx > 0 -> "Moving right"
                        abs(dx) > abs(dy) -> "Moving left"
                        dy > 0 -> "Moving down"
                        else -> "Moving up"
                    }
                    MotionReport(id, direction, speed)
                }
            }
        }
    }
}
