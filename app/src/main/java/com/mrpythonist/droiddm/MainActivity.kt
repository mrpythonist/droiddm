package com.mrpythonist.droiddm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.mrpythonist.droiddm.core.integration.SharedUrlExtractor
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.ui.navigation.DroidDmNavHost
import com.mrpythonist.droiddm.ui.panel.DownloadPanelActivity
import com.mrpythonist.droiddm.ui.theme.DroidDMTheme
import kotlinx.coroutines.launch

/**
 * Single activity. Phase 1 reads the onboarding flag from DataStore and
 * routes to onboarding or home. Phase 5 adds the Share menu: another
 * app sharing text into DroidDM forwards the first link in it to the
 * download panel, which checks the link before offering a download.
 * A share goes straight to the panel even before onboarding is done:
 * the panel is self-contained and the user asked for this link.
 */
class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // The user may have revoked the overlay permission in Settings:
        // stop the floating button instead of leaving it up without it.
        OverlayController.stopIfPermissionRevoked(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Single top: a share while the app is already open arrives here.
        handleShareIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (handleShareIntent(intent)) return
        val appPreferences = (application as DroidDMApplication).appPreferences
        setContent {
            DroidDMTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val onboardingCompleted by appPreferences.onboardingCompleted
                        .collectAsState(initial = null)
                    when (val completed = onboardingCompleted) {
                        null -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                        else -> DroidDmNavHost(
                            onboardingCompleted = completed,
                            onOnboardingFinished = {
                                lifecycleScope.launch {
                                    appPreferences.setOnboardingCompleted(true)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    /**
     * Handles an incoming `ACTION_SEND` of text: extracts the first
     * link in the shared text and opens the download panel with it.
     * When the shared text has no link, the panel still opens, with an
     * empty link field for the user to type into. Returns true when
     * the intent was a share (the caller then skips the normal UI).
     */
    private fun handleShareIntent(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_SEND) return false
        if (intent.type != "text/plain") return false
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val panelIntent = Intent(this, DownloadPanelActivity::class.java).apply {
            putExtra(
                DownloadPanelActivity.EXTRA_SHARED_URL,
                SharedUrlExtractor.firstUrl(sharedText),
            )
        }
        startActivity(panelIntent)
        finish()
        return true
    }
}
