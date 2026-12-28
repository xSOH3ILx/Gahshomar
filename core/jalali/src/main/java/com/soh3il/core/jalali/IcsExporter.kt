package com.soh3il.core.jalali

import com.soh3il.core.model.Reminder
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** RFC 5545 writer for reminders, including the Jalali recurrence extension. */
object IcsExporter {

    /**
     * صدور رویدادها در قالب فایل استاندارد جهانی iCalendar (RFC 5545)
     */
    fun exportParts(reminders: List<Reminder>, zone: ZoneId = CalendarTimeZone.current): Sequence<String> = sequence {
        suspend fun SequenceScope<String>.emitBatch(batch: List<Reminder>) {
            val text = exportToIcsString(batch, zone)
            if (text.count { it == '\n' } <= IcsParser.MAX_LINES &&
                text.toByteArray().size <= IcsParser.MAX_STREAM_BYTES) {
                val restored = IcsParser.importFromIcsStream(text.byteInputStream(), strict = true, zoneId = zone)
                require(restored.size == batch.size)
                yield(text)
            } else {
                require(batch.size > 1) { "حجم یک یادآور بیش از حد مجاز است" }
                val split = batch.size / 2
                emitBatch(batch.subList(0, split))
                emitBatch(batch.subList(split, batch.size))
            }
        }
        if (reminders.isEmpty()) emitBatch(emptyList())
        for (start in reminders.indices step IcsParser.MAX_EVENTS) {
            emitBatch(reminders.subList(start, minOf(start + IcsParser.MAX_EVENTS, reminders.size)))
        }
    }

    fun exportToIcsString(
        reminders: List<Reminder>,
        zoneId: ZoneId = CalendarTimeZone.current
    ): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//SOH3IL//Persian Calendar//FA\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")
        sb.append("METHOD:PUBLISH\r\n")
        appendTimeZone(sb, zoneId)

        val nowStr = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())

        reminders.forEach { rem ->
            val gDate = DateConverter.fromJalali(rem.jalaliYear, rem.jalaliMonth, rem.jalaliDay).gregorian

            val dtStart = String.format(
                Locale.ROOT,
                "%04d%02d%02dT%02d%02d00",
                gDate.year, gDate.monthValue, gDate.dayOfMonth,
                rem.hour, rem.minute
            )

            sb.append("BEGIN:VEVENT\r\n")
            sb.append(foldLine("UID:soh3il-${rem.id}-${rem.jalaliYear}${rem.jalaliMonth}${rem.jalaliDay}@soh3il.app"))
            sb.append("\r\n")
            sb.append("DTSTAMP:$nowStr\r\n")
            if (rem.allDay) {
                val end = gDate.plusDays((rem.durationMinutes / 1440).coerceAtLeast(1).toLong())
                sb.append("DTSTART;VALUE=DATE:${dtStart.take(8)}\r\n")
                sb.append("DTEND;VALUE=DATE:${end.format(DateTimeFormatter.BASIC_ISO_DATE)}\r\n")
            } else {
                sb.append(foldLine("DTSTART;TZID=${zoneId.id}:$dtStart")).append("\r\n")
                if (rem.durationMinutes > 0) {
                    val end = gDate.atTime(rem.hour, rem.minute).plusMinutes(rem.durationMinutes.toLong())
                    val stamp = end.format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT))
                    sb.append(foldLine("DTEND;TZID=${zoneId.id}:$stamp")).append("\r\n")
                }
            }
            if (rem.location.isNotBlank()) sb.append(foldLine("LOCATION:${escapeIcs(rem.location)}")).append("\r\n")
            sb.append(foldLine("SUMMARY:${escapeIcs(rem.title)}"))
            sb.append("\r\n")
            if (rem.description.isNotBlank()) {
                sb.append(foldLine("DESCRIPTION:${escapeIcs(rem.description)}"))
                sb.append("\r\n")
            }

            val rrule = IcsRecurrenceCodec.standardRrule(rem)
            if (rrule != null) {
                sb.append(foldLine(rrule))
                sb.append("\r\n")
            }
            sb.append(foldLine("X-SOH3IL-RECURRENCE:${IcsRecurrenceCodec.xRecurrence(rem)}"))
            sb.append("\r\n")
            sb.append("X-SOH3IL-ENABLED:${rem.isEnabled}\r\n")
            sb.append("X-SOH3IL-COUNTDOWN:${rem.showCountdown}\r\n")
            sb.append("X-SOH3IL-COLOR:${rem.colorHex}\r\n")

            rem.preReminders.forEach { pre ->
                val minutes = pre.toMinutes()
                sb.append("BEGIN:VALARM\r\n")
                sb.append("ACTION:DISPLAY\r\n")
                sb.append(foldLine("DESCRIPTION:${escapeIcs(rem.title)}"))
                sb.append("\r\n")
                if (minutes % 1440 == 0L) {
                    sb.append("TRIGGER:-P${minutes / 1440}D\r\n")
                } else if (minutes % 60 == 0L) {
                    sb.append("TRIGGER:-PT${minutes / 60}H\r\n")
                } else {
                    sb.append("TRIGGER:-PT${minutes}M\r\n")
                }
                sb.append("END:VALARM\r\n")
            }

            sb.append("END:VEVENT\r\n")
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    // Preserve the zone's historical DST transitions for external iCalendar consumers.
    private fun appendTimeZone(sb: StringBuilder, zoneId: ZoneId) {
        val rules = zoneId.rules
        val transitions = rules.transitions
        val initial = transitions.firstOrNull()?.offsetBefore ?: rules.getOffset(Instant.EPOCH)
        val format = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT)
        sb.append("BEGIN:VTIMEZONE\r\nTZID:${zoneId.id}\r\n")
        sb.append("BEGIN:STANDARD\r\nDTSTART:00010101T000000\r\n")
        sb.append("TZOFFSETFROM:${icsOffset(initial)}\r\nTZOFFSETTO:${icsOffset(initial)}\r\nEND:STANDARD\r\n")
        transitions.forEach { transition ->
            val kind = if (rules.isDaylightSavings(transition.instant.plusSeconds(1))) "DAYLIGHT" else "STANDARD"
            sb.append("BEGIN:$kind\r\n")
            sb.append("DTSTART:${format.format(transition.dateTimeBefore)}\r\n")
            sb.append("TZOFFSETFROM:${icsOffset(transition.offsetBefore)}\r\n")
            sb.append("TZOFFSETTO:${icsOffset(transition.offsetAfter)}\r\nEND:$kind\r\n")
        }
        sb.append("END:VTIMEZONE\r\n")
    }

    private fun icsOffset(offset: ZoneOffset): String {
        val seconds = kotlin.math.abs(offset.totalSeconds)
        val sign = if (offset.totalSeconds < 0) "-" else "+"
        val hhmm = String.format(Locale.ROOT, "%s%02d%02d", sign, seconds / 3600, seconds % 3600 / 60)
        return if (seconds % 60 == 0) hhmm else hhmm + String.format(Locale.ROOT, "%02d", seconds % 60)
    }

    fun foldLine(line: String): String {
        if (line.toByteArray(Charsets.UTF_8).size <= 75) return line
        val out = StringBuilder()
        val current = StringBuilder()
        var byteCount = 0
        var first = true
        for (codePoint in line.codePoints().toArray()) {
            val ch = String(Character.toChars(codePoint))
            val charBytes = ch.toByteArray(Charsets.UTF_8).size
            val max = if (first) 75 else 74
            if (byteCount + charBytes > max && current.isNotEmpty()) {
                if (!first) out.append("\r\n ")
                out.append(current)
                current.clear()
                byteCount = 0
                first = false
            }
            current.append(ch)
            byteCount += charBytes
        }
        if (current.isNotEmpty()) {
            if (!first) out.append("\r\n ")
            out.append(current)
        }
        return out.toString()
    }

    fun escapeIcs(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", "\\n")
    }

}
