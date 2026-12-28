package com.soh3il.feature.calendar

import com.soh3il.core.jalali.*
import com.soh3il.core.model.Reminder
import kotlin.math.roundToInt

internal data class Slot(val start: Int, val end: Int) {
    fun drag(minutes: Float, handle: Int): Slot {
        val delta = (minutes / 15).roundToInt() * 15
        return when (handle) {
            -1 -> copy(start = (start + delta).coerceIn(0, end - 15))
            1 -> copy(end = (end + delta).coerceIn(start + 15, 1440))
            else -> {
                val move = delta.coerceIn(-start, 1440 - end)
                Slot(start + move, end + move)
            }
        }
    }
}

internal data class Block(val event: Reminder, val time: Slot, val lane: Int = 0, val lanes: Int = 1)

// Use half-open wall-clock intervals. A meeting ending at 11 frees its column at 11.
internal fun timeline(date: JalaliDate, events: List<Reminder>): List<Block> {
    val segments = buildList<Block> {
        for (event in events) {
            if (event.allDay) continue
            fun addAt(start: Long) {
                val end = start + (event.durationMinutes.takeIf { it > 0 } ?: 30)
                add(Block(event, Slot(start.coerceAtLeast(0).toInt(), end.coerceAtMost(1440).toInt())))
            }
            event.continuationOn(date)?.let { addAt(event.startMinute - (date.toJdn() - it.toJdn()) * 1440) }
            if (event.startsOn(date)) addAt(event.startMinute.toLong())
        }
    }.sortedWith(compareBy({ it.time.start }, { it.time.end }, { it.event.id }))
    val ends = mutableListOf<Int>()
    val assigned = mutableListOf<Block>()
    return buildList {
        fun finish() {
            assigned.forEach { add(it.copy(lanes = ends.size)) }
            assigned.clear()
            ends.clear()
        }
        for (block in segments) {
            if (ends.all { it <= block.time.start }) finish()
            val lane = ends.indexOfFirst { it <= block.time.start }.let { if (it == -1) ends.size else it }
            if (lane == ends.size) ends.add(block.time.end) else ends[lane] = block.time.end
            assigned += block.copy(lane = lane)
        }
        finish()
    }
}
