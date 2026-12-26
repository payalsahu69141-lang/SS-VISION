package ai.ssvision.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * Minimal launch screen for the SS.VISION Android foundation.
 *
 * Camera and screen capture are intentionally not started here.
 * Each input adapter will request consent at the point the user enables it.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val status = TextView(this).apply {
            text = "SS.VISION\n\nAndroid vision foundation\n\nCamera and screen input are not active."
            textSize = 20f
            setPadding(32, 48, 32, 32)
        }
        setContentView(status)
    }
}
