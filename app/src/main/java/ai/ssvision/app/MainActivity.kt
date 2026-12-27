package ai.ssvision.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import android.app.AlertDialog
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    companion object { private const val CAMERA_PERMISSION_REQUEST = 410 }
    private lateinit var previewView: PreviewView
    private lateinit var overlayView: VisionOverlayView
    private lateinit var statusView: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var cameraExecutor: ExecutorService
    private val motionTracker = MotionTracker()
    private val latestMotionById = mutableMapOf<Int, MotionReport>()
    private var latestDetections: List<VisionDetection> = emptyList()
    private val detector: ObjectDetector by lazy {
        val options = ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects().enableClassification().build()
        ObjectDetection.getClient(options)
    }
    private var detectorCreated = false
    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var cameraRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(12, 18, 28))
            setPadding(20, 24, 20, 20)
        }
        root.addView(TextView(this).apply {
            text = "SS.VISION"; textSize = 26f; setTextColor(Color.WHITE); gravity = Gravity.CENTER_VERTICAL
        })
        root.addView(TextView(this).apply {
            text = "REAL-TIME VISION ENGINE  •  ON-DEVICE"; textSize = 12f
            setTextColor(Color.rgb(110, 210, 190)); setPadding(0, 4, 0, 16)
        })
        val cameraLayer = FrameLayout(this)
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER; setBackgroundColor(Color.BLACK)
            contentDescription = "Live back-camera preview"
        }
        overlayView = VisionOverlayView(this).apply {
            contentDescription = "Live object detection boxes. Tap a box for object details."
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            onObjectSelected = { showObjectDetails(it) }
        }
        cameraLayer.addView(previewView, FrameLayout.LayoutParams(-1, -1))
        cameraLayer.addView(overlayView, FrameLayout.LayoutParams(-1, -1))
        root.addView(cameraLayer, LinearLayout.LayoutParams(-1, 0, 1f))
        statusView = TextView(this).apply {
            text = "Camera is off. Tap Start camera to begin."; textSize = 14f
            setTextColor(Color.WHITE); setPadding(0, 12, 0, 12)
        }
        root.addView(statusView)
        startButton = Button(this).apply { text = "Start camera"; setOnClickListener { requestCameraAndStart() } }
        root.addView(startButton, LinearLayout.LayoutParams(-1, -2))
        stopButton = Button(this).apply { text = "Stop camera"; isEnabled = false; setOnClickListener { stopCamera() } }
        root.addView(stopButton, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun showObjectDetails(item: VisionDetection) {
        val confidence = item.confidence?.let { String.format(Locale.US, "%.1f%%", it * 100f) } ?: "Not provided by model"
        val id = item.trackingId?.toString() ?: "Unavailable"
        val centerX = (item.bounds.left + item.bounds.right) / 2f
        val centerY = (item.bounds.top + item.bounds.bottom) / 2f
        val xPercent = centerX / item.frameWidth * 100f
        val yPercent = centerY / item.frameHeight * 100f
        val boxWidth = item.bounds.width().toFloat().coerceAtLeast(1f)
        val boxHeight = item.bounds.height().toFloat().coerceAtLeast(1f)
        val aspect = boxWidth / boxHeight
        val shapeEstimate = when {
            aspect > 1.6f -> "Wide / horizontal"
            aspect < 0.62f -> "Tall / vertical"
            else -> "Compact / near-square"
        }
        val centerX = (item.bounds.left + item.bounds.right) / 2f
        val centerY = (item.bounds.top + item.bounds.bottom) / 2f
        val nearby = latestDetections.filter { it.trackingId != item.trackingId }.take(8).map { other ->
            val ox = (other.bounds.left + other.bounds.right) / 2f
            val oy = (other.bounds.top + other.bounds.bottom) / 2f
            val horizontal = when {
                ox < centerX - boxWidth * 0.5f -> "left"
                ox > centerX + boxWidth * 0.5f -> "right"
                else -> "near the same horizontal line"
            }
            val vertical = when {
                oy < centerY - boxHeight * 0.5f -> "above"
                oy > centerY + boxHeight * 0.5f -> "below"
                else -> "near the same vertical line"
            }
            "• " + other.label + ": " + vertical + ", " + horizontal
        }.joinToString("\n").ifEmpty { "No other objects currently detected" }
        val motion = item.trackingId?.let { latestMotionById[it] }
        val movement = motion?.let {
            val speed = it.pixelSpeedPerSecond?.let { value -> String.format(Locale.US, "%.1f px/s", value) } ?: "Measuring"
            it.direction + " • " + speed
        } ?: "Not available"
        val message = "Detected label: " + item.label +
            "\nConfidence: " + confidence +
            "\nTracking ID: " + id +
            "\nFrame position: " + String.format(Locale.US, "X %.1f%%, Y %.1f%%", xPercent, yPercent) +
            "\nBounding box (image px): L " + item.bounds.left + ", T " + item.bounds.top +
            ", R " + item.bounds.right + ", B " + item.bounds.bottom +
            "\nMovement: " + movement +
            "\nShape estimate (bounding-box ratio): " + shapeEstimate +
            "\nNearby objects (image-relative):\n" + nearby +
            "\n\nNote: Shape and spatial relations are rough image estimates, not verified physical properties."
        AlertDialog.Builder(this)
            .setTitle("Object details")
            .setMessage(message)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun requestCameraAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            startCamera()
        else requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
            else statusView.text = "Camera permission denied. Camera remains off."
        }
    }

    private fun startCamera() {
        if (cameraRunning) return
        statusView.text = "Starting camera…"
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                val activeDetector = detector
                detectorCreated = true
                val frameAnalyzer = VisionFrameAnalyzer(activeDetector, { results ->
                    runOnUiThread {
                        if (!cameraRunning) return@runOnUiThread
                        overlayView.setDetections(results)
                        latestDetections = results
                        val motion = motionTracker.update(results, SystemClock.elapsedRealtime())
                        latestMotionById.clear()
                        motion.forEach { report -> report.trackingId?.let { latestMotionById[it] = report } }
                        val details = results.take(6).mapIndexed { index, item ->
                            val confidence = item.confidence?.let { String.format(Locale.US, "%.0f%%", it * 100f) } ?: "N/A"
                            val movement = motion.getOrNull(index)
                            val movementText = movement?.let {
                                val speed = it.pixelSpeedPerSecond?.let { value -> String.format(Locale.US, "%.1f px/s", value) } ?: "measuring"
                                " • " + it.direction + " • " + speed
                            }.orEmpty()
                            (index + 1).toString() + ". " + item.label + " — " + confidence + movementText
                        }.joinToString("\n")
                        statusView.text = "LIVE • " + results.size + " object(s) spotted" +
                            if (details.isEmpty()) "\nNo objects detected" else "\n" + details
                    }
                }, { message ->
                    runOnUiThread { if (cameraRunning) statusView.text = "Vision error: " + message }
                })
                analysis.setAnalyzer(cameraExecutor, frameAnalyzer)
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                imageAnalysis = analysis
                cameraRunning = true
                startButton.isEnabled = false
                stopButton.isEnabled = true
                statusView.text = "Live camera active. Detecting objects on this device…"
            } catch (error: Exception) {
                cameraRunning = false
                statusView.text = "Could not start camera: " + error.localizedMessage
                startButton.isEnabled = true
                stopButton.isEnabled = false
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun stopCamera() {
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        cameraProvider?.unbindAll()
        cameraRunning = false
        latestMotionById.clear()
        latestDetections = emptyList()
        if (::overlayView.isInitialized) overlayView.setDetections(emptyList())
        if (::startButton.isInitialized) startButton.isEnabled = true
        if (::stopButton.isInitialized) stopButton.isEnabled = false
        if (::statusView.isInitialized) statusView.text = "Camera stopped. No frames are being analyzed."
    }

    override fun onDestroy() {
        stopCamera()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        if (detectorCreated) detector.close()
        super.onDestroy()
    }
}
