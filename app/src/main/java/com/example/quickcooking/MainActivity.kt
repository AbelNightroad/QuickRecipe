package com.example.quickcooking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.quickcooking.ui.QuickCookingApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as QuickCookingApplication
        setContent {
            QuickCookingApp(app)
        }
    }
}
