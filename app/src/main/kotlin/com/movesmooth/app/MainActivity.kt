package com.movesmooth.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.movesmooth.app.trip.TripService
import com.movesmooth.app.ui.MoveSmoothRoot
import com.movesmooth.app.ui.theme.MoveSmoothTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoveSmoothTheme { MoveSmoothRoot(container) }
        }
    }

    override fun onStart() {
        super.onStart()
        // Android only lets location tracking begin while the app is on screen, so this is
        // where a trip planned earlier picks up its tracking.
        TripService.startIfNeeded(this)
    }
}
