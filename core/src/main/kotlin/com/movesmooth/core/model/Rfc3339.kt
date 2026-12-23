package com.movesmooth.core.model

/** Reads and writes UTC timestamps such as 2026-12-23T17:28:00Z without java.time. */
object Rfc3339 {
    private val PATTERN = Regex("""(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d):(\d\d)(?:\.\d+)?Z""")
    private const val DAY_MS = 86_400_000L

    fun parse(text: String): EpochMillis? {
        val parts = PATTERN.matchEntire(text)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
        val (year, month, day) = parts
        val seconds = parts[3] * 3600L + parts[4] * 60L + parts[5]
        return daysFromEpoch(year, month, day) * DAY_MS + seconds * 1000
    }

    fun format(time: EpochMillis): String {
        val days = time.floorDiv(DAY_MS)
        val seconds = (time.mod(DAY_MS) / 1000).toInt()
        val (year, month, day) = dateFromEpoch(days)
        fun two(n: Int) = n.toString().padStart(2, '0')
        return "$year-${two(month)}-${two(day)}T${two(seconds / 3600)}:${two(seconds / 60 % 60)}:${two(seconds % 60)}Z"
    }

    // Standard civil-calendar arithmetic, counting years from March so leap days fall at the end.

    private fun daysFromEpoch(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = y.floorDiv(400)
        val yearOfEra = y - era * 400
        val dayOfYear = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146_097L + dayOfEra - 719_468
    }

    private fun dateFromEpoch(days: Long): Triple<Int, Int, Int> {
        val z = days + 719_468
        val era = z.floorDiv(146_097L)
        val dayOfEra = (z - era * 146_097).toInt()
        val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val shifted = (5 * dayOfYear + 2) / 153
        val month = if (shifted < 10) shifted + 3 else shifted - 9
        val year = (yearOfEra + era * 400).toInt() + if (month <= 2) 1 else 0
        return Triple(year, month, dayOfYear - (153 * shifted + 2) / 5 + 1)
    }
}
