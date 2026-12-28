package com.soh3il.core.jalali

import com.soh3il.core.model.PreReminder
import com.soh3il.core.model.RecurrenceType
import com.soh3il.core.model.Reminder
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

object IcsParser {

    private val validStart = Regex("[0-9]{8}(T([01][0-9]|2[0-3])[0-5][0-9]([0-5][0-9])?)?")
    const val MAX_EVENTS = 5_000
    const val MAX_STREAM_BYTES = 10 * 1024 * 1024L // 10MB limit
    const val MAX_LINES = 200_000 // bounds line-count amplification inside the byte limit

    /**
     * خواندن ایمن رویدادها از فایل ICS ورودی مطابق با RFC 5545 (با پشتیبانی از Line Unfolding،
     * مهار سرریز حافظه با سقف ۱۰ مگابایت و حداکثر ۵,۰۰۰ رویداد، و پاک‌سازی کاراکترهای کنترلی).
     */
    fun importFromIcsStream(
        inputStream: InputStream,
        maxEvents: Int = MAX_EVENTS,
        strict: Boolean = false,
        zoneId: ZoneId = CalendarTimeZone.current
    ): List<Reminder> {
        val reminders = mutableListOf<Reminder>()
        val eventLimit = maxEvents.coerceIn(0, MAX_EVENTS)
        if (eventLimit == 0) return emptyList()

        val reader = IcsBoundedInputStream(inputStream, MAX_STREAM_BYTES).bufferedReader(Charsets.UTF_8)
        val unfoldedLines = mutableListOf<String>()
        var currentBuilder: StringBuilder? = null
        var lineCount = 0

        for (rawLine in reader.lineSequence()) {
            lineCount++
            require(lineCount <= MAX_LINES) { "تعداد خطوط فایل تقویم فراتر از سقف مجاز است" }
            if (rawLine.startsWith(" ") || rawLine.startsWith("\t")) {
                currentBuilder?.append(rawLine.substring(1))
            } else {
                currentBuilder?.let { unfoldedLines.add(it.toString()) }
                currentBuilder = StringBuilder(rawLine)
            }
        }
        currentBuilder?.let { unfoldedLines.add(it.toString()) }
        if (strict) {
            require(unfoldedLines.any { it.trim().equals("BEGIN:VCALENDAR", true) } &&
                unfoldedLines.any { it.trim().equals("END:VCALENDAR", true) }) { "ساختار فایل تقویم معتبر نیست" }
        }

        var inEvent = false
        var inAlarm = false
        var currentSummary = ""
        var currentDescription = ""
        var location = ""
        var endProperty = ""
        var currentDtStart = ""
        var currentDtStartZoneId: ZoneId? = null
        var currentDtStartIsUtc = false
        var currentRrule = ""
        var currentXRecurrence = ""
        var currentCountdown = false
        var currentEnabled = true
        var currentColor = "#2563EB"
        val currentPreReminders = mutableListOf<PreReminder>()

        for (line in unfoldedLines) {
            val trimmed = line.trim()
            if (strict && trimmed.equals("METHOD:CANCEL", ignoreCase = true)) {
                throw IllegalArgumentException("فایل لغو رویداد پشتیبانی نمی‌شود")
            } else if (trimmed.equals("BEGIN:VEVENT", ignoreCase = true)) {
                if (strict && inEvent) throw IllegalArgumentException("ساختار رویدادها معتبر نیست")
                inEvent = true
                inAlarm = false
                currentSummary = ""
                currentDescription = ""
                location = ""
                endProperty = ""
                currentDtStart = ""
                currentDtStartZoneId = null
                currentDtStartIsUtc = false
                currentRrule = ""
                currentXRecurrence = ""
                currentCountdown = false
                currentEnabled = true
                currentColor = "#2563EB"
                currentPreReminders.clear()
            } else if (trimmed.equals("BEGIN:VALARM", ignoreCase = true)) {
                inAlarm = true
            } else if (trimmed.equals("END:VALARM", ignoreCase = true)) {
                inAlarm = false
            } else if (trimmed.equals("END:VEVENT", ignoreCase = true)) {
                if (inEvent && currentSummary.isNotBlank() && currentDtStart.length >= 8) {
                    val sanitizedSummary = sanitizeText(currentSummary)
                    val sanitizedDescription = sanitizeText(currentDescription)
                    val parsed = parseEventToReminder(
                        summary = sanitizedSummary,
                        description = sanitizedDescription,
                        location = location, endProperty = endProperty,
                        dtStart = currentDtStart,
                        dtStartZoneId = currentDtStartZoneId,
                        dtStartIsUtc = currentDtStartIsUtc,
                        rrule = currentRrule,
                        xRecurrence = currentXRecurrence,
                        preReminders = currentPreReminders.toList(),
                        showCountdown = currentCountdown, isEnabled = currentEnabled, colorHex = currentColor, strict = strict,
                        zoneId = zoneId
                    )
                    if (parsed != null) {
                        if (strict && reminders.size >= eventLimit) throw IllegalArgumentException("تعداد رویدادهای فایل بیش از سقف مجاز است")
                        reminders.add(parsed)
                        if (!strict && reminders.size >= eventLimit) {
                            break
                        }
                    }
                }
                if (strict && (currentSummary.isBlank() || currentDtStart.length < 8)) {
                    throw IllegalArgumentException("عنوان یا تاریخ یکی از رویدادها معتبر نیست")
                }
                inEvent = false
                inAlarm = false
            } else if (inEvent) {
                if (inAlarm) {
                    if (trimmed.startsWith("TRIGGER:", ignoreCase = true) ||
                        trimmed.startsWith("TRIGGER;", ignoreCase = true)) {
                        val parameters = trimmed.substringBefore(":").split(";").drop(1)
                        val unsupported = parameters.any {
                            it.equals("RELATED=END", ignoreCase = true) ||
                                it.startsWith("VALUE=DATE-TIME", ignoreCase = true)
                        }
                        if (!unsupported) {
                            currentPreReminders.add(IcsAlarmDuration.parse(trimmed.substringAfter(":").trim()))
                        }
                    }
                } else {
                    when {
                        trimmed.startsWith("SUMMARY:", ignoreCase = true) ||
                            trimmed.startsWith("SUMMARY;", ignoreCase = true) ->
                            currentSummary = unescapeIcs(trimmed.substringAfter(":"))
                        trimmed.startsWith("DESCRIPTION:", ignoreCase = true) ||
                            trimmed.startsWith("DESCRIPTION;", ignoreCase = true) ->
                            currentDescription = unescapeIcs(trimmed.substringAfter(":"))
                        trimmed.startsWith("LOCATION:", true) || trimmed.startsWith("LOCATION;", true) ->
                            location = sanitizeText(unescapeIcs(trimmed.substringAfter(":")))
                        trimmed.startsWith("DTEND:", true) || trimmed.startsWith("DTEND;", true) ||
                            trimmed.startsWith("DURATION:", true) -> {
                            if (strict) require(endProperty.isEmpty())
                            endProperty = trimmed
                        }
                        trimmed.startsWith("DTSTART:", ignoreCase = true) -> {
                            currentDtStart = trimmed.substring(8)
                            currentDtStartIsUtc = currentDtStart.endsWith("Z", ignoreCase = true)
                        }
                        trimmed.startsWith("DTSTART;", ignoreCase = true) -> {
                            val property = trimmed.substringBefore(":")
                            currentDtStart = trimmed.substringAfter(":")
                            currentDtStartIsUtc = currentDtStart.endsWith("Z", ignoreCase = true)
                            val tzid = property.split(";")
                                .firstOrNull { it.startsWith("TZID=", ignoreCase = true) }
                                ?.substringAfter("=")
                            currentDtStartZoneId = tzid?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                            if (strict && tzid != null && currentDtStartZoneId == null) throw IllegalArgumentException("منطقهٔ زمانی رویداد شناخته نشد")
                        }
                        trimmed.startsWith("RRULE:", ignoreCase = true) ->
                            currentRrule = trimmed.substring(6)
                        trimmed.startsWith("X-SOH3IL-RECURRENCE:", ignoreCase = true) ->
                            currentXRecurrence = trimmed.substringAfter(":")
                        trimmed.startsWith("X-SOH3IL-ENABLED:", ignoreCase = true) ->
                            currentEnabled = trimmed.substringAfter(":").equals("true", ignoreCase = true)
                        trimmed.startsWith("X-SOH3IL-COUNTDOWN:", true) ->
                            currentCountdown = trimmed.substringAfter(":").equals("true", true)
                        trimmed.startsWith("X-SOH3IL-COLOR:", ignoreCase = true) -> {
                            val value = trimmed.substringAfter(":")
                            if (value.matches(Regex("#[0-9A-Fa-f]{6}"))) currentColor = value
                        }
                        strict && (trimmed.startsWith("EXDATE", true) || trimmed.startsWith("RDATE", true) || trimmed.startsWith("RECURRENCE-ID", true) || trimmed.startsWith("EXRULE", true) || trimmed.equals("STATUS:CANCELLED", true)) ->
                            throw IllegalArgumentException("استثنای تکرار ICS پشتیبانی نمی‌شود")
                    }
                }
            }
        }

        if (strict && (inEvent || inAlarm)) throw IllegalArgumentException("رویداد ناتمام در فایل تقویم وجود دارد")
        return reminders
    }

    private fun parseEventToReminder(
        summary: String,
        description: String,
        location: String, endProperty: String,
        dtStart: String,
        rrule: String,
        dtStartZoneId: ZoneId? = null,
        dtStartIsUtc: Boolean = false,
        xRecurrence: String = "",
        preReminders: List<PreReminder> = emptyList(),
        showCountdown: Boolean,
        isEnabled: Boolean = true,
        colorHex: String = "#2563EB",
        strict: Boolean = false,
        zoneId: ZoneId = CalendarTimeZone.current
    ): Reminder? {
        return runCatching {
            val normalizedDtStart = dtStart.removeSuffix("Z").removeSuffix("z")
            if (strict) require(normalizedDtStart.matches(validStart)) { "تاریخ یا ساعت نامعتبر است" }
            val year = normalizedDtStart.substring(0, 4).toInt()
            val month = normalizedDtStart.substring(4, 6).toInt()
            val day = normalizedDtStart.substring(6, 8).toInt()

            var hour = 9
            var minute = 0
            val hasTime = normalizedDtStart.contains("T") && normalizedDtStart.length >= 13
            if (hasTime) {
                val timePart = normalizedDtStart.substringAfter("T")
                hour = timePart.substring(0, 2).toIntOrNull() ?: 9
                minute = timePart.substring(2, 4).toIntOrNull() ?: 0
            }

            val sourceDateTime = LocalDateTime.of(
                LocalDate.of(year, month, day),
                LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            )
            val sourceZone = when {
                dtStartIsUtc -> ZoneOffset.UTC
                else -> dtStartZoneId ?: zoneId
            }
            val localDateTime = if (hasTime) {
                ZonedDateTime.of(sourceDateTime, sourceZone)
                    .withZoneSameInstant(zoneId)
                    .toLocalDateTime()
            } else {
                sourceDateTime
            }
            val jResult = DateConverter.fromGregorian(
                localDateTime.year,
                localDateTime.monthValue,
                localDateTime.dayOfMonth
            )
            val recurrence = if (xRecurrence.isNotBlank()) {
                IcsRecurrenceCodec.parseXRecurrence(xRecurrence, strict)
            } else {
                IcsRecurrenceCodec.parseStandardRrule(rrule, strict)
            }
            if (strict && recurrence.type != RecurrenceType.NONE && (dtStartIsUtc || (dtStartZoneId != null && dtStartZoneId != zoneId))) {
                throw IllegalArgumentException("تکرار با منطقهٔ زمانی متفاوت از تقویم پشتیبانی نمی‌شود")
            }
            if (strict && recurrence.type in setOf(RecurrenceType.MONTHLY_JALALI, RecurrenceType.YEARLY_JALALI) && recurrence.dayOfMonth != null) {
                require(recurrence.dayOfMonth == jResult.jalali.day) { "روز تکرار با تاریخ شروع یکسان نیست" }
            }
            if (recurrence.type == RecurrenceType.MONTHLY_GREGORIAN || recurrence.type == RecurrenceType.YEARLY_GREGORIAN) {
                require(recurrence.dayOfMonth == null || recurrence.dayOfMonth == localDateTime.dayOfMonth) {
                    "روز مبنای تکرار میلادی با تاریخ شروع یکسان نیست"
                }
            }

            Reminder(
                title = summary,
                location = location, allDay = !hasTime,
                durationMinutes = parseSpan(endProperty, localDateTime, !hasTime, zoneId),
                description = description,
                jalaliYear = jResult.jalali.year,
                jalaliMonth = jResult.jalali.month,
                jalaliDay = jResult.jalali.day,
                hour = localDateTime.hour,
                minute = localDateTime.minute,
                recurrence = recurrence,
                preReminders = preReminders,
                showCountdown = showCountdown,
                isEnabled = isEnabled,
                colorHex = colorHex
            )
        }.getOrElse { error ->
            if (strict) throw IllegalArgumentException("یکی از رویدادهای فایل معتبر یا قابل پشتیبانی نیست: ${error.message}", error)
            null
        }
    }

    fun unescapeIcs(text: String): String {
        return buildString {
            var index = 0
            while (index < text.length) {
                val char = text[index++]
                if (char == '\\' && index < text.length) {
                    when (val escaped = text[index++]) {
                        'n', 'N' -> append('\n')
                        '\\', ';', ',' -> append(escaped)
                        else -> { append('\\'); append(escaped) }
                    }
                } else append(char)
            }
        }
    }

    fun sanitizeText(text: String): String {
        return text.filter { ch ->
            ch == '\n' || ch == '\t' || (!ch.isISOControl() && ch != '\uFEFF')
        }
    }
}
