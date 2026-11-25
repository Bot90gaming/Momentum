package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.configureAppCheck
import com.example.ui.MomentumAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout and render auth-gated Compose UI
        enableEdgeToEdge()
        setContent {
            MomentumAppRoot()
        }
    }
}
