package com.movesmooth.core.text

import com.movesmooth.core.model.EpochMillis
import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.dateWithTimeIntervalSince1970

actual fun EpochMillis.asTime(): String = NSDateFormatter().apply {
    dateStyle = NSDateFormatterNoStyle
    timeStyle = NSDateFormatterShortStyle
}.stringFromDate(toDate())

internal actual fun isSameDay(a: EpochMillis, b: EpochMillis): Boolean =
    NSCalendar.currentCalendar.isDate(a.toDate(), inSameDayAsDate = b.toDate())

private fun EpochMillis.toDate(): NSDate = NSDate.dateWithTimeIntervalSince1970(this / 1000.0)
