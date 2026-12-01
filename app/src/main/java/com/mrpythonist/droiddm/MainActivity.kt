package com.mrpythonist.droiddm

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
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.ui.navigation.DroidDmNavHost
import com.mrpythonist.droiddm.ui.theme.DroidDMTheme
import kotlinx.coroutines.launch

/**
 * Single activity. Phase 1 reads the onboarding flag from DataStore and
 * routes to onboarding or home. Later phases add share intents and
 * overlay callbacks here.
 */
class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // The user may have revoked the overlay permission in Settings:
        // stop the floating button instead of leaving it up without it.
        OverlayController.stopIfPermissionRevoked(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
}
