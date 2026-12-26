package ai.ssvision.app

import android.graphics.ImageFormat
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetector
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** Processes one camera frame at a time and always releases its ImageProxy. */
class VisionFrameAnalyzer(
    private val detector: ObjectDetector,
    private val onResults: (List<String>) -> Unit,
    private val onError: (String) -> Unit
) : ImageAnalysis.Analyzer {
    private val processing = AtomicBoolean(false)

    override fun analyze(imageProxy: ImageProxy) {
        if (!processing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null || imageProxy.format != ImageFormat.YUV_420_888) {
            imageProxy.close()
            processing.set(false)
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                onResults(objects.map { item ->
                    val label = item.labels.maxByOrNull { it.confidence }
                    if (label == null) {
                        "Object (unclassified)"
                    } else {
                        val score = String.format(Locale.US, "%.2f", label.confidence)
                        "${label.text} — $score"
                    }
                })
            }
            .addOnFailureListener { error ->
                onError(error.localizedMessage ?: "Object detection failed")
            }
            .addOnCompleteListener {
                imageProxy.close()
                processing.set(false)
            }
    }
}
