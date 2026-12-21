package com.declic.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.declic.app.ui.navigation.DeclicApp
import com.declic.app.ui.theme.DeclicTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as DeclicApplication).container
        setContent {
            DeclicTheme {
                DeclicApp(appContainer = appContainer)
            }
        }
    }
}
