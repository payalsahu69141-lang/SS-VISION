package ai.ssvision.app

object SceneSummaryBuilder {
    fun build(detections: List<VisionDetection>): String {
        if (detections.isEmpty()) return "Scene summary: No objects detected in this frame."
        val grouped = detections.groupingBy { it.label }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        val groupsText = grouped.joinToString(", ") { entry ->
            if (entry.value == 1) entry.key else entry.key + " ×" + entry.value
        }
        val strongest = detections.mapNotNull { it.confidence }.maxOrNull()
        val confidenceText = if (strongest == null) "" else
            " • strongest label " + String.format(java.util.Locale.US, "%.0f%%", strongest * 100f)
        return "Scene summary: " + detections.size + " object(s) detected — " +
            groupsText + confidenceText
    }
}
