package com.declic.app.ui.quickcapture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.declic.app.DeclicApplication

/**
 * Ultra-lightweight translucent overlay Activity launched from QuickDumpWidget
 * or QuickCaptureTileService. Saves a thought to INBOX and closes immediately.
 */
class QuickCaptureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as DeclicApplication).container
        setContent {
            CaptureHost(
                container = container,
                onFinish = ::finish,
            )
        }
    }
}
