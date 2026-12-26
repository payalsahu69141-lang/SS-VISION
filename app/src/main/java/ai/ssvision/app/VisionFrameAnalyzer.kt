package ai.ssvision.app

import android.graphics.ImageFormat
import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetector
import java.util.concurrent.atomic.AtomicBoolean

data class VisionDetection(val label: String, val confidence: Float?, val trackingId: Int?, val bounds: Rect, val frameWidth: Int, val frameHeight: Int)

class VisionFrameAnalyzer(
    private val detector: ObjectDetector,
    private val onResults: (List<VisionDetection>) -> Unit,
    private val onError: (String) -> Unit
) : ImageAnalysis.Analyzer {
    private val processing = AtomicBoolean(false)
    override fun analyze(imageProxy: ImageProxy) {
        if (!processing.compareAndSet(false, true)) { imageProxy.close(); return }
        val mediaImage = imageProxy.image
        if (mediaImage == null || imageProxy.format != ImageFormat.YUV_420_888) {
            imageProxy.close(); processing.set(false); return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        val rotated = rotation == 90 || rotation == 270
        val frameWidth = if (rotated) imageProxy.height else imageProxy.width
        val frameHeight = if (rotated) imageProxy.width else imageProxy.height
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                onResults(objects.map { item ->
                    val bestLabel = item.labels.maxByOrNull { it.confidence }
                    VisionDetection(bestLabel?.text ?: "Unclassified object", bestLabel?.confidence,
                        item.trackingId, Rect(item.boundingBox), frameWidth, frameHeight)
                })
            }
            .addOnFailureListener { error -> onError(error.localizedMessage ?: "Object detection failed") }
            .addOnCompleteListener { imageProxy.close(); processing.set(false) }
    }
}
