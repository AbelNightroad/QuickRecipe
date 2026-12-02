package com.github.abelnightroad

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.github.abelnightroad.ui.QuickCookingApp
import com.github.abelnightroad.ui.main.SharedText
import com.github.abelnightroad.ui.main.sharedTextFrom
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val sharedText = MutableStateFlow<SharedText?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A rotation re-delivers the original launch intent; only a fresh share should fire.
        if (savedInstanceState == null) {
            sharedText.value = sharedTextFrom(intent)
        }
        val app = application as QuickCookingApplication
        setContent {
            val shared by sharedText.collectAsState()
            QuickCookingApp(
                application = app,
                sharedText = shared,
                onSharedTextConsumed = { sharedText.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedText.value = sharedTextFrom(intent)
    }
}
