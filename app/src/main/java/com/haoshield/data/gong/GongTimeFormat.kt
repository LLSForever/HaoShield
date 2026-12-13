package com.haoshield.data.gong

import android.content.Context
import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Clock times the way this phone shows them: 13:55 or 1:55 pm, by the person's own setting. */
object GongTimeFormat {

    fun format(context: Context, time: LocalTime): String = formatter(context).format(time)

    fun format(context: Context, instant: Instant): String =
        format(context, instant.atZone(ZoneId.systemDefault()).toLocalTime())

    private fun formatter(context: Context): DateTimeFormatter =
        if (DateFormat.is24HourFormat(context)) {
            DateTimeFormatter.ofPattern("H:mm", Locale.getDefault())
        } else {
            DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        }
}
