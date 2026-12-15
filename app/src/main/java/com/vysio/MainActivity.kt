package com.vysio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vysio.ui.VysioRoot
import dagger.hilt.android.AndroidEntryPoint
import com.vysio.ui.theme.VysioTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VysioTheme { VysioRoot() }
        }
    }
}
