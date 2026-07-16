package com.github.abelnightroad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.abelnightroad.ui.QuickCookingApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as QuickCookingApplication
        setContent {
            QuickCookingApp(app)
        }
    }
}
