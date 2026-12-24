package com.movesmooth.core.text

import com.movesmooth.core.model.EpochMillis
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

actual fun EpochMillis.asTime(): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(this))

internal actual fun isSameDay(a: EpochMillis, b: EpochMillis): Boolean {
    val first = Calendar.getInstance().also { it.timeInMillis = a }
    val second = Calendar.getInstance().also { it.timeInMillis = b }
    return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
}
