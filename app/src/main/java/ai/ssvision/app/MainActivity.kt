package ai.ssvision.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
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
    private lateinit var statusView: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var cameraExecutor: ExecutorService
    private val motionTracker = MotionTracker()
    private val detector: ObjectDetector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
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
            text = "SS.VISION"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
        })
        root.addView(TextView(this).apply {
            text = "REAL-TIME VISION ENGINE  •  ON-DEVICE"
            textSize = 12f
            setTextColor(Color.rgb(110, 210, 190))
            setPadding(0, 4, 0, 16)
        })
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            setBackgroundColor(Color.BLACK)
            contentDescription = "Live back-camera preview"
        }
        root.addView(previewView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        statusView = TextView(this).apply {
            text = "Camera is off. Tap Start camera to begin."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 16, 0, 16)
            contentDescription = "Vision and motion analysis results"
        }
        root.addView(statusView)
        startButton = Button(this).apply {
            text = "Start camera"
            setOnClickListener { requestCameraAndStart() }
        }
        root.addView(startButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        stopButton = Button(this).apply {
            text = "Stop camera"
            isEnabled = false
            setOnClickListener { stopCamera() }
        }
        root.addView(stopButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        setContentView(root)
    }

    private fun requestCameraAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) startCamera() else requestPermissions(
            arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults: IntArray
    ) {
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
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                val activeDetector = detector
                detectorCreated = true
                val frameAnalyzer = VisionFrameAnalyzer(
                    detector = activeDetector,
                    onResults = { results ->
                        runOnUiThread {
                            if (!cameraRunning) return@runOnUiThread
                            val motion = motionTracker.update(results, SystemClock.elapsedRealtime())
                            val details = results.take(8).mapIndexed { index, item ->
                                val confidence = item.confidence?.let {
                                    String.format(Locale.US, "%.2f", it)
                                } ?: "label unavailable"
                                val tracking = item.trackingId?.let { " • ID " + it }.orEmpty()
                                val movement = motion.getOrNull(index)
                                val motionText = movement?.let {
                                    val speed = it.pixelSpeedPerSecond?.let { value ->
                                        String.format(Locale.US, "%.1f px/s", value)
                                    } ?: "measuring"
                                    " • " + it.direction + " • " + speed
                                }.orEmpty()
                                (index + 1).toString() + ". " + item.label + " — " +
                                    confidence + tracking + motionText
                            }.joinToString("\n")
                            statusView.text = "Live analysis active • " + results.size +
                                " object(s)\n" + SceneSummaryBuilder.build(results) +
                                if (details.isEmpty()) "" else "\n" + details +
                                "\nMotion speed is image-relative (px/s), not real-world speed."
                        }
                    },
                    onError = { message ->
                        runOnUiThread {
                            if (cameraRunning) statusView.text = "Vision error: " + message
                        }
                    }
                )
                analysis.setAnalyzer(cameraExecutor, frameAnalyzer)
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                imageAnalysis = analysis
                cameraRunning = true
                startButton.isEnabled = false
                stopButton.isEnabled = true
                statusView.text = "Live camera active. Analyzing frames on this device…"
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
        if (::startButton.isInitialized) startButton.isEnabled = true
        if (::stopButton.isInitialized) stopButton.isEnabled = false
        if (::statusView.isInitialized) statusView.text =
            "Camera stopped. No frames are being analyzed."
    }

    override fun onDestroy() {
        stopCamera()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        if (detectorCreated) detector.close()
        super.onDestroy()
    }
}
