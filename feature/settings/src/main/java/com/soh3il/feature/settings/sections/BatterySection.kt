package com.soh3il.feature.settings.sections

import android.app.AlarmManager
import android.os.Build
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soh3il.core.designsystem.components.FarsiBadge
import com.soh3il.core.designsystem.components.FarsiCard
import com.soh3il.feature.settings.components.SettingsSectionHeader

fun openBatteryOptimization(context: Context) {
    try {
        // Let the user choose the app from the system list instead of requesting
        // a direct Doze exemption from inside the app.
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        context.startActivity(intent)
    } catch (e: Exception) {
        try {
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            context.startActivity(fallback)
        } catch (e2: Exception) {
            openAppDetailsSettings(context)
        }
    }
}

fun openAppDetailsSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

@Composable
fun BatterySection(
    context: Context,
    isIgnoringBattery: Boolean,
    onShowAutoStartDialog: () -> Unit
) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager?.canScheduleExactAlarms() == true
    SettingsSectionHeader(
        title = "سیستم و پایداری زنگ‌ها",
        subtitle = "کاهش محدودیت‌های پس‌زمینه؛ زمان تحویل به تنظیمات و سیستم‌عامل نیز وابسته است",
        icon = Icons.Default.BatteryAlert
    )
    Spacer(modifier = Modifier.height(6.dp))

    FarsiCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "وضعیت بهینه‌سازی باتری سیستم:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (isIgnoringBattery) {
                    FarsiBadge(text = "باتری بدون محدودیت", isHoliday = false)
                } else {
                    FarsiBadge(text = "نیازمند اقدام", isHoliday = true)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "اندروید ممکن است تحویل هشدار را به تأخیر بیندازد. برداشتن محدودیت باتری به پایداری کمک می‌کند، اما زمان دقیق را تضمین نمی‌کند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!exactAllowed) {
                Text(
                    text = "زنگ دقیق در دسترس نیست؛ یادآورها ممکن است با تأخیر نمایش داده شوند.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { openBatteryOptimization(context) },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("تنظیم باتری (Unrestricted)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onShowAutoStartDialog,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("شروع خودکار و پس‌زمینه", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
