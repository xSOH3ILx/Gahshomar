package com.soh3il.calendar.widget

import androidx.compose.runtime.Composable
import com.soh3il.core.designsystem.components.FarsiSwitchRow

@Composable
internal fun WidgetEventOptions(kind: WidgetKind, options: WidgetOptions, saving: Boolean, change: (WidgetOptions) -> Unit) {
    if (kind == WidgetKind.AGENDA) FarsiSwitchRow(
        title = "نمایش ۱۴ روز آینده", subtitle = "در حالت خاموش، ۷ روز نمایش داده می‌شود",
        checked = options.agendaDays == 14,
        onCheckedChange = { if (!saving) change(options.copy(agendaDays = if (it) 14 else 7)) }
    )
    if (kind == WidgetKind.MONTH) {
        FarsiSwitchRow(title = "ماه ساده", subtitle = "فقط نشانگر رویداد، بدون عنوان",
            checked = options.simpleMonth, onCheckedChange = { if (!saving) change(options.copy(simpleMonth = it)) })
        FarsiSwitchRow(title = "شمارهٔ هفته‌های سال", subtitle = "در اندازهٔ بزرگ",
            checked = options.weekNumbers, onCheckedChange = { if (!saving) change(options.copy(weekNumbers = it)) })
    }
    if (options.showReminders) FarsiSwitchRow(
        title = "نمایش تقویم‌های منتخب گوشی",
        subtitle = "تقویم‌ها را در تنظیمات برنامه انتخاب کنید. این گزینه فقط برای همین ویجت است.",
        checked = options.includeDevice,
        onCheckedChange = { if (!saving) change(options.copy(includeDevice = it)) }
    )
}
