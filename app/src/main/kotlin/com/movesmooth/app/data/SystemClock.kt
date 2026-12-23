package com.movesmooth.app.data

import com.movesmooth.core.port.Clock

object SystemClock : Clock {
    override fun now(): Long = System.currentTimeMillis()
}
