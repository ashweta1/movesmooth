package com.movesmooth.app

import android.app.Application
import android.content.Context
import com.movesmooth.app.trip.TripNotifications

class MoveSmoothApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        TripNotifications.createChannels(this)
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as MoveSmoothApp).container
