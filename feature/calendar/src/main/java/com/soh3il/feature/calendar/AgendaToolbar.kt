package com.soh3il.feature.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate

// Observe real vertical gestures without consuming any list movement. Restoring a date or changing
// the result set must not dismiss the search field.
@Composable
internal fun rememberAgendaScroll(onShowFilters: (Boolean) -> Unit): NestedScrollConnection {
    val update by rememberUpdatedState(onShowFilters)
    val threshold = with(LocalDensity.current) { 20.dp.toPx() }
    return remember(threshold) {
        object : NestedScrollConnection {
            private var distance = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val delta = consumed.y + available.y.coerceAtLeast(0f)
                if (delta * distance < 0f) distance = 0f
                distance += delta
                if (kotlin.math.abs(distance) >= threshold) {
                    update(distance > 0f)
                    distance = 0f
                }
                return Offset.Zero
            }
        }
    }
}

@Composable
internal fun AgendaToolbar(
    date: JalaliDate,
    filtersVisible: Boolean,
    activeFilters: Int,
    countdownsVisible: Boolean,
    onToggleFilters: () -> Unit,
    onPickMonth: () -> Unit,
    onToday: () -> Unit,
    onToggleCountdowns: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        val showCountdownLabel = maxWidth >= 374.dp * scale
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onPickMonth, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text("${date.monthNameFa} ${date.year.toPersianDigits()}", Modifier.weight(1f, fill = false))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            TextButton(onClick = onToday) { Text("امروز") }
            val label = if (countdownsVisible) "بستن شمارش معکوس" else "شمارش معکوس"
            if (showCountdownLabel) {
                TextButton(onClick = onToggleCountdowns) { Text(if (countdownsVisible) "بستن" else label) }
            } else {
                IconButton(onClick = onToggleCountdowns) {
                    Icon(Icons.Default.Timer, label, tint = if (countdownsVisible) colors.primary else colors.onSurfaceVariant)
                }
            }
            IconButton(
                onClick = onToggleFilters,
                modifier = Modifier.semantics {
                    stateDescription = if (activeFilters == 0) "بدون فیلتر فعال"
                        else "${activeFilters.toPersianDigits()} فیلتر فعال"
                }
            ) {
                BadgedBox(badge = {
                    if (activeFilters > 0 && !filtersVisible) Badge { Text(activeFilters.toPersianDigits()) }
                }) {
                    Icon(
                        Icons.Default.Tune,
                        if (filtersVisible) "جمع کردن جستجو و فیلترها" else "نمایش جستجو و فیلترها",
                        tint = if (filtersVisible || activeFilters > 0) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
