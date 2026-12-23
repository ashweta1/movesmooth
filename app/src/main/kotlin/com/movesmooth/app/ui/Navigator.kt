package com.movesmooth.app.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel

enum class Screen { HOME, OPTIONS, DETAIL, TRIP, SETTINGS }

/** A plain back stack. Five screens with no deep links don't need a navigation library. */
class Navigator : ViewModel() {
    private val stack = mutableStateListOf(Screen.HOME)
    val current: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun open(screen: Screen) {
        if (current != screen) stack.add(screen)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.size - 1)
    }

    /** Goes to [screen] with only Home behind it. */
    fun resetTo(screen: Screen) {
        stack.clear()
        stack.add(Screen.HOME)
        open(screen)
    }
}
