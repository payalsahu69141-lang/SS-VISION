package ai.ssvision.app

import android.graphics.ImageFormat
import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetector
import java.util.concurrent.atomic.AtomicBoolean

data class VisionDetection(
    val label: String,
    val confidence: Float?,
    val trackingId: Int?,
    val bounds: Rect
)

class VisionFrameAnalyzer(
    private val detector: ObjectDetector,
    private val onResults: (List<VisionDetection>) -> Unit,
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
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                onResults(objects.map { item ->
                    val bestLabel = item.labels.maxByOrNull { it.confidence }
                    VisionDetection(
                        bestLabel?.text ?: "Unclassified object",
                        bestLabel?.confidence,
                        item.trackingId,
                        Rect(item.boundingBox)
                    )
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
