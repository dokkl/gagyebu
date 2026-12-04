package com.dokkl.gagyebu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dokkl.gagyebu.ui.navigation.AppNavHost
import com.dokkl.gagyebu.ui.theme.GagyebuTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GagyebuTheme {
                AppNavHost()
            }
        }
    }
}
