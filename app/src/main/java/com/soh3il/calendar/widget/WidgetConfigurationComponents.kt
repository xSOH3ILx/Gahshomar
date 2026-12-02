package com.soh3il.calendar.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.util.SizeF
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal fun WidgetPreviewCard(kind: WidgetKind, options: WidgetOptions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "پیش‌نمایش روی صفحه اصلی",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0F172A),
                            Color(0xFF1E3A8A),
                            Color(0xFF334155),
                        ),
                    ),
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(kind, options, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun WidgetConfigurationBottomBar(
    saving: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onSave,
                enabled = !saving,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (saving) "در حال ذخیره" else "ذخیره تغییرات")
            }
            TextButton(onClick = onCancel, enabled = !saving) {
                Text("انصراف")
            }
        }
    }
}

@Composable
internal fun WidgetPreview(kind: WidgetKind, options: WidgetOptions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val data = remember { WidgetSnapshot.preview() }
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val previewWidthDp = if (kind == WidgetKind.COMPACT) {
            minOf(maxWidth.value, 132f)
        } else {
            maxWidth.value.coerceAtLeast(kind.defaultSize.width)
        }
        val previewHeightDp = if (kind == WidgetKind.COMPACT) 132f else kind.defaultSize.height
        val renderSize = remember(previewWidthDp, previewHeightDp) {
            SizeF(previewWidthDp, previewHeightDp)
        }
        AndroidView(
            factory = {
                object : AppWidgetHostView(it) {
                    override fun onInterceptTouchEvent(event: MotionEvent?) = true
                }.apply {
                    val info = AppWidgetManager.getInstance(context).installedProviders.first { p ->
                        p.provider == kind.component(context)
                    }
                    setAppWidget(-1, info)
                    setPadding(0, 0, 0, 0)
                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    setOnTouchListener { _, _ -> true }
                }
            },
            update = { frame ->
                val preview = WidgetRenderer.render(context, kind, -1, data, renderSize, options)
                frame.updateAppWidget(preview)
            },
            modifier = Modifier
                .width(previewWidthDp.dp)
                .height(previewHeightDp.dp),
        )
    }
}
