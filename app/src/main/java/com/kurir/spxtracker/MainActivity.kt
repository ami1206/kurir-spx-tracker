package com.kurir.spxtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kurir.spxtracker.ui.navigation.AppNavGraph
import com.kurir.spxtracker.ui.theme.SpxDropOffTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as SpxTrackerApplication).container

        setContent {
            SpxDropOffTrackerTheme {
                AppNavGraph(appContainer = appContainer)
            }
        }
    }
}
