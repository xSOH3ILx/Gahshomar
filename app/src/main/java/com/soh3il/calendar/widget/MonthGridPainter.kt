package com.soh3il.calendar.widget

import androidx.core.graphics.withTranslation
import androidx.core.graphics.createBitmap
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.soh3il.core.designsystem.utils.toPersianDigits
import com.soh3il.core.jalali.JalaliDate
import kotlin.math.min

/**
 * Canvas-based month grid renderer inspired by persian-calendar's DayPainter:
 * each cell is drawn layer by layer (today/holiday circles, day number, dot
 * indicators) instead of using per-cell TextViews.
 */
internal data class MonthCell(
    val day: Int,
    val isToday: Boolean,
    val isHoliday: Boolean,
    val hasReminder: Boolean,
    val isOutsideMonth: Boolean = false,
    val eventLabel: String? = null,
    val eventColor: Int? = null,
)

internal class MonthGridPainter private constructor(    private val cellWidth: Float,
    private val cellHeight: Float,
    private val colors: WidgetPalette,
    private val typeface: Typeface,
) {
    private val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val circleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = this@MonthGridPainter.typeface }
    private val textBounds = Rect()

    companion object {
        fun render(
            context: Context,
            widthPx: Int,
            heightPx: Int,
            rows: Int,
            cells: List<MonthCell>,
            colors: WidgetPalette,
            textScale: Float,
            firstWeek: Int = 1,
            weekWidthPx: Float = 0f,
        ): Bitmap {
            val typeface = ResourcesCompat.getFont(context, com.soh3il.core.designsystem.R.font.vazirmatn_bold)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val bitmap = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val painter = MonthGridPainter(
                cellWidth = (widthPx - weekWidthPx) / 7f,
                cellHeight = heightPx / rows.toFloat(),
                colors = colors,
                typeface = typeface,
            )
            if (weekWidthPx > 0) {
                val ink = painter.textPaint.apply {
                    color = colors.secondary
                    textAlign = Paint.Align.CENTER
                    textSize = min(weekWidthPx * .42f, painter.cellHeight * .42f) * textScale
                }
                repeat(rows) { row ->
                    val baseline = (row + .5f) * painter.cellHeight - (ink.ascent() + ink.descent()) / 2
                    canvas.drawText((firstWeek + row).toPersianDigits(), widthPx - weekWidthPx / 2, baseline, ink)
                }
                ink.textAlign = Paint.Align.LEFT
            }
            cells.forEachIndexed { index, cell ->
                val row = index / 7
                val column = index % 7
                val translationX = (6 - column) * painter.cellWidth // RTL: first column is right-most
                val translationY = row * painter.cellHeight
                canvas.withTranslation(translationX, translationY) {
                    painter.drawCell(this, cell, textScale)
                }
            }
            return bitmap
        }
    }

    private fun drawCell(canvas: Canvas, cell: MonthCell, textScale: Float) {
        if (cell.day <= 0) return
        val cx = cellWidth / 2f
        val minSide = min(cellWidth, cellHeight)
        val hasEvent = !cell.eventLabel.isNullOrBlank()

        if (cell.isOutsideMonth) {
            val number = cell.day.toPersianDigits()
            textPaint.color = withAlpha(colors.secondary, if (colors.isDark) 105 else 125)
            textPaint.textSize = (minSide * 0.30f * textScale).coerceAtLeast(1f)
            textPaint.getTextBounds(number, 0, number.length, textBounds)
            val textWidth = textPaint.measureText(number)
            canvas.drawText(
                number,
                cx - textWidth / 2f,
                cellHeight / 2f - textBounds.exactCenterY(),
                textPaint,
            )
            return
        }

        val centerY = if (hasEvent) cellHeight * 0.31f else cellHeight / 2f
        val radius = minSide * if (hasEvent) 0.255f else 0.40f

        if (cell.isToday) {
            circleFill.color = colors.accent
            canvas.drawCircle(cx, centerY, radius, circleFill)
        } else if (cell.isHoliday) {
            circleFill.color = withAlpha(colors.holidayContainer, if (colors.isDark) 135 else 175)
            canvas.drawCircle(cx, centerY, radius, circleFill)
            circleStroke.strokeWidth = (minSide * 0.03f).coerceAtLeast(1.5f)
            circleStroke.color = withAlpha(colors.holiday, if (colors.isDark) 95 else 75)
            canvas.drawCircle(cx, centerY, radius - circleStroke.strokeWidth / 2f, circleStroke)
        } else if (cell.hasReminder && !hasEvent) {
            circleFill.color = withAlpha(colors.accentContainer, if (colors.isDark) 115 else 145)
            canvas.drawCircle(cx, centerY, radius, circleFill)
        }

        val number = cell.day.toPersianDigits()
        textPaint.color = when {
            cell.isToday -> colors.onAccent
            cell.isHoliday -> colors.holiday
            else -> colors.text
        }
        val dotRadius = (minSide * 0.058f).coerceAtLeast(1.2f)
        val maxTextSize = radius * if (cell.hasReminder && !hasEvent) 1.06f else 1.18f
        textPaint.textSize = (minSide * (if (hasEvent) 0.30f else 0.37f) * textScale).coerceAtMost(maxTextSize)
        textPaint.getTextBounds(number, 0, number.length, textBounds)
        val textWidth = textPaint.measureText(number)
        canvas.drawText(number, cx - textWidth / 2f, centerY - textBounds.exactCenterY(), textPaint)

        if (hasEvent) {
            drawEventChip(canvas, cell, minSide)
        } else if (cell.hasReminder) {
            dotPaint.color = when {
                cell.isToday -> colors.onAccent
                cell.isHoliday -> colors.holiday
                else -> colors.accent
            }
            val dotY = min(centerY + radius * 0.74f, cellHeight - dotRadius * 1.4f)
            canvas.drawCircle(cx, dotY, dotRadius, dotPaint)
        }
    }

    private fun drawEventChip(canvas: Canvas, cell: MonthCell, minSide: Float) {
        val chipHeight = (minSide * 0.28f).coerceIn(10f, 14f)
        val horizontalInset = (cellWidth * 0.05f).coerceAtLeast(1f)
        val chipWidth = (cellWidth - horizontalInset * 2f).coerceAtLeast(1f)
        val chipTop = cellHeight - chipHeight - (cellHeight * 0.06f).coerceAtLeast(2f)
        val fill = cell.eventColor ?: colors.accent
        circleFill.color = withAlpha(fill, if (colors.isDark) 235 else 220)
        canvas.drawRoundRect(
            horizontalInset,
            chipTop,
            horizontalInset + chipWidth,
            chipTop + chipHeight,
            chipHeight / 2f,
            chipHeight / 2f,
            circleFill,
        )

        textPaint.textSize = (chipHeight * 0.68f).coerceAtLeast(6f)
        textPaint.color = if (ColorUtils.calculateLuminance(fill) > 0.55) {
            android.graphics.Color.BLACK
        } else {
            android.graphics.Color.WHITE
        }
        val label = TextUtils.ellipsize(
            cell.eventLabel ?: return,
            textPaint,
            (chipWidth - chipHeight * 0.5f).coerceAtLeast(1f),
            TextUtils.TruncateAt.END,
        ).toString()
        textPaint.getTextBounds(label, 0, label.length, textBounds)
        canvas.drawText(
            label,
            cellWidth / 2f - textPaint.measureText(label) / 2f,
            chipTop + chipHeight / 2f - textBounds.exactCenterY(),
            textPaint,
        )
    }
}

private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
