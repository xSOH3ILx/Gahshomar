package com.soh3il.core.jalali

import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal fun parseSpan(property: String, start: LocalDateTime, allDay: Boolean, zone: ZoneId): Int {
    if (property.isEmpty()) return if (allDay) 1440 else 0
    val value = property.substringAfter(':')
    val span = when {
        property.startsWith("DURATION:", true) -> Duration.parse(value)
        allDay -> Duration.ofDays(java.time.temporal.ChronoUnit.DAYS.between(
            start.toLocalDate(), LocalDate.parse(value, DateTimeFormatter.BASIC_ISO_DATE)))
        else -> {
            val formatter = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmm[ss]", Locale.ROOT)
                .withResolverStyle(ResolverStyle.STRICT)
            val stamp = LocalDateTime.parse(value.removeSuffix("Z"), formatter)
            val tz = property.substringBefore(':').split(';').firstOrNull { it.startsWith("TZID=", true) }
            val source = when {
                value.endsWith("Z") -> ZoneOffset.UTC
                tz != null -> ZoneId.of(tz.substringAfter('='))
                else -> zone
            }
            val end = if (source == zone) stamp else stamp.atZone(source).withZoneSameInstant(zone).toLocalDateTime()
            Duration.between(start, end)
        }
    }
    val minutes = span.toMinutes()
    require(minutes in 1..Int.MAX_VALUE.toLong() && (!allDay || minutes % 1440 == 0L))
    return minutes.toInt()
}
