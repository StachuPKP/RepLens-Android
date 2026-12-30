package com.local.replens

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.local.replens.ui.RepLensRoot
import com.local.replens.ui.theme.RepLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0D0D10")),
        )
        super.onCreate(savedInstanceState)

        setContent {
            RepLensTheme {
                RepLensRoot()
            }
        }
    }
}
