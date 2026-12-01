package com.mrpythonist.droiddm.ui.panel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.mrpythonist.droiddm.MainActivity
import com.mrpythonist.droiddm.ui.theme.DroidDMTheme
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The contextual download action panel (Phase 5).
 *
 * Opened by tapping the floating button, or by sharing a link into
 * DroidDM from another app (MainActivity forwards the share here).
 * Single top: tapping the button while the panel is already open
 * reuses it and hands it the new link, instead of stacking panels.
 *
 * The panel is a thin shell over [DownloadPanelScreen]: it owns the
 * incoming link and the navigation out, nothing else.
 */
class DownloadPanelActivity : ComponentActivity() {

    companion object {
        /** A URL to prefill and check, from a share or an overlay tap. */
        const val EXTRA_SHARED_URL = "com.mrpythonist.droiddm.panel.EXTRA_SHARED_URL"
    }

    /** The latest incoming link; the screen auto-checks it when it changes. */
    private val incomingUrl = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUrl.value = intent?.getStringExtra(EXTRA_SHARED_URL)
        setContent {
            DroidDMTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DownloadPanelScreen(
                        incomingUrl = incomingUrl,
                        onOpenApp = {
                            val intent = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                            startActivity(intent)
                            finish()
                        },
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // A second tap/share while the panel is open: hand the new link
        // to the screen instead of opening a second panel.
        incomingUrl.value = intent.getStringExtra(EXTRA_SHARED_URL)
    }
}
