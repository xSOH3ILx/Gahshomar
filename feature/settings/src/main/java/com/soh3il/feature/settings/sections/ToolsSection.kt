package com.soh3il.feature.settings.sections

import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.designsystem.components.FarsiCard
import com.soh3il.core.designsystem.components.FarsiSwitchRow
import com.soh3il.feature.settings.components.SettingsSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsSection(
    onOpenDateConverter: () -> Unit,
    onExportIcsClick: (() -> Unit)?,
    importIcsLauncher: ActivityResultLauncher<String>,
    onSyncCalendarClick: (() -> Unit)? = null,
    onWidgetsClick: (() -> Unit)? = null,
    backupControls: @Composable () -> Unit = {},
    onAutoBackupToggled: ((Boolean) -> Unit)? = null,
    onCalendarZoneChanged: (() -> Unit)? = null
) {
    SettingsSectionHeader(
        title = "ابزارها و گاه‌شماری",
        subtitle = "مبدل سه‌گانه تاریخ و پشتیبان‌گیری استاندارد جهانی تقویم",
        icon = Icons.Default.DateRange
    )
    Spacer(modifier = Modifier.height(6.dp))

    FarsiCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (onWidgetsClick != null) {
                OutlinedButton(onClick = onWidgetsClick, modifier = Modifier.fillMaxWidth()) {
                    Text("افزودن ویجت به صفحهٔ اصلی")
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Date Converter Tool
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "مبدل پیشرفته تاریخ",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "تبدیل بلادرنگ تاریخ‌های خورشیدی، میلادی و قمری، تحلیل کبیسه و حیوان سال.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onOpenDateConverter,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("باز کردن", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Universal Calendar Backup & Transfer (ICS)
            Text(
                text = "پشتیبان‌گیری و انتقال تقویم (فرمت جهانی iCalendar / ICS):",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "گاه‌شمار تکرار خورشیدی را حفظ می‌کند. سایر تقویم‌ها فقط نوبت اول را می‌بینند. برای انتقال فهرست‌های بزرگ همهٔ فایل‌های خروجی را به‌ترتیب وارد کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onExportIcsClick?.invoke() },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("صدور ICS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { importIcsLauncher.launch("text/calendar") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ورود ICS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Auto backup toggle
            val context = androidx.compose.ui.platform.LocalContext.current
            var autoBackup by remember { mutableStateOf(UserPreferences.isAutoBackupEnabled(context)) }
            FarsiSwitchRow(
                title = "پشتیبان‌گیری خودکار روزانه",
                subtitle = "همهٔ یادآورها تقریباً روزی یک بار در حافظهٔ برنامه ذخیره می‌شوند. ۷ نسخهٔ آخر نگه داشته می‌شود. برای حفظ اطلاعات پیش از حذف برنامه، خروجی بگیرید.",
                checked = autoBackup,
                onCheckedChange = { enabled ->
                    autoBackup = enabled
                    onAutoBackupToggled?.invoke(enabled)
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            backupControls()

            // Calendar time zone: device (local) or the official Tehran clock.
            var zoneMode by remember { mutableStateOf(UserPreferences.getCalendarZone(context)) }
            Text(
                text = "منطقه زمانی تقویم:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "«دستگاه» تاریخ و یادآورها را با ساعت محلی نمایش می‌دهد؛ «تهران» تاریخ رسمی ایران را مبنا قرار می‌دهد.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                listOf("DEVICE" to "دستگاه", "TEHRAN" to "تهران").forEachIndexed { index, (name, label) ->
                    val selected = zoneMode == name
                    SegmentedButton(
                        selected = selected,
                        onClick = {
                            zoneMode = name
                            UserPreferences.setCalendarZone(context, name)
                            com.soh3il.core.jalali.CalendarTimeZone.current =
                                com.soh3il.core.jalali.CalendarTimeZone.resolvePreference(name)
                            onCalendarZoneChanged?.invoke()
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        icon = {}
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "همگام‌سازی با تقویم دستگاه و Google Calendar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "یادآورهای فعال را ثبت یا به‌روزرسانی می‌کند؛ ویرایش‌های دستی همان رویدادها ممکن است جایگزین شوند. موارد حذف‌شده یا غیرفعال برای تأیید حذف نمایش داده می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            )
            OutlinedButton(
                onClick = { onSyncCalendarClick?.invoke() },
                enabled = onSyncCalendarClick != null,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("همگام‌سازی اکنون", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}
