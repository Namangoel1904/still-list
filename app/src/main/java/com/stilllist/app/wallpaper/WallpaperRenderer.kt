package com.stilllist.app.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.stilllist.app.data.TaskJsonCodec
import com.stilllist.app.model.ScrimStyle
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TemplateCatalog
import com.stilllist.app.model.TodoTask
import com.stilllist.app.model.WallpaperSettings
import com.stilllist.app.model.WallpaperTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure static-bitmap renderer that composites a calming abstract template
 * with crisp, distraction-free typography for the user's to-do list.
 *
 * Uses memory-safe inSampleSize decoding and deterministic recycling so
 * older devices (2-3 GB RAM, 3000 mAh battery) handle it effortlessly.
 */
object WallpaperRenderer {

    fun render(
        context: Context,
        tasks: List<TodoTask>,
        settings: WallpaperSettings,
        width: Int,
        height: Int
    ): Bitmap {
        val safeW = width.coerceIn(320, 1440)
        val safeH = height.coerceIn(480, 3200)

        val template = if (settings.templateId == TemplateCatalog.CUSTOM_ID && !settings.customImageUri.isNullOrBlank()) {
            TemplateCatalog.customFallbackTemplate(settings.customUseDarkText)
        } else {
            TemplateCatalog.findById(settings.templateId)
        }

        val outBitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)

        // 1. Draw background template (or custom photo) center-cropped
        val bgBitmap = loadBackgroundBitmap(context, template, settings, safeW, safeH)
        if (bgBitmap != null) {
            drawCenterCrop(canvas, bgBitmap, safeW, safeH)
            bgBitmap.recycle()
        } else {
            canvas.drawColor(template.scrimColor)
        }

        // For custom photos, apply a soft atmospheric tint so text remains legible
        if (settings.templateId == TemplateCatalog.CUSTOM_ID && !settings.customImageUri.isNullOrBlank()) {
            val tintPaint = Paint().apply {
                color = if (template.isDark) Color.argb(95, 16, 18, 20) else Color.argb(85, 248, 246, 241)
            }
            canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), tintPaint)
        }

        // Scale unit anchored to 1080px reference width so proportions match previews and real phones
        val u = safeW / 1080f
        val fontScale = settings.fontSize.scale

        val horizontalMargin = 86f * u
        val cardPadX = 54f * u
        val cardPadTop = 52f * u
        val cardPadBottom = 46f * u
        val contentLeft = horizontalMargin + cardPadX
        val contentRight = safeW - horizontalMargin - cardPadX
        val maxContentWidth = (contentRight - contentLeft).roundToInt().coerceAtLeast(120)

        // Prepare typography
        val serifBold = Typeface.create("serif", Typeface.NORMAL)
        val sansRegular = Typeface.create("sans-serif", Typeface.NORMAL)
        val sansMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.mutedTextColor
            textSize = 27f * u * fontScale
            typeface = sansMedium
            letterSpacing = 0.16f
        }

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.headingColor
            textSize = 54f * u * fontScale
            typeface = serifBold
            letterSpacing = 0.03f
        }

        val progressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.mutedTextColor
            textSize = 26f * u * fontScale
            typeface = sansRegular
        }

        val taskPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.primaryTextColor
            textSize = 37f * u * fontScale
            typeface = sansRegular
        }

        val completedTaskPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.completedTextColor
            textSize = 37f * u * fontScale
            typeface = sansRegular
            isStrikeThruText = true
        }

        val emptyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.mutedTextColor
            textSize = 34f * u * fontScale
            typeface = serifBold
        }

        val morePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = template.mutedTextColor
            textSize = 28f * u * fontScale
            typeface = sansRegular
        }

        val checkboxSize = 34f * u * fontScale
        val checkboxGap = 28f * u * fontScale
        val dotSpace = 22f * u
        val taskTextWidth = (maxContentWidth - checkboxSize - checkboxGap - dotSpace)
            .roundToInt()
            .coerceAtLeast(100)

        val (visibleTasks, overflowCount) = TaskJsonCodec.selectForWallpaper(
            tasks = tasks,
            showCompleted = settings.showCompleted,
            maxVisible = settings.maxVisibleTasks
        )

        val totalCount = tasks.size
        val doneCount = tasks.count { it.isDone }

        val dateText = if (settings.showDate) {
            SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault())
        } else {
            ""
        }
        val headingText = settings.headingTitle.trim()

        // Measure total content height first so we can center/anchor the panel & scrim cleanly
        var totalHeight = cardPadTop

        if (dateText.isNotEmpty()) {
            totalHeight += textLineHeight(datePaint) + (10f * u)
        }
        if (headingText.isNotEmpty()) {
            totalHeight += textLineHeight(headingPaint) + (12f * u)
        }
        if (settings.showProgress && totalCount > 0) {
            totalHeight += textLineHeight(progressPaint) + (10f * u)
            totalHeight += 6f * u // minimal progress bar thickness
            totalHeight += 28f * u
        } else if (dateText.isNotEmpty() || headingText.isNotEmpty()) {
            totalHeight += 22f * u
        }

        // Divider line spacing
        if (dateText.isNotEmpty() || headingText.isNotEmpty() || (settings.showProgress && totalCount > 0)) {
            totalHeight += 24f * u
        }

        // Pre-build task StaticLayouts so measurement & drawing match 1:1
        val itemGap = 28f * u * fontScale
        val taskLayouts = visibleTasks.map { task ->
            val paint = if (task.isDone) completedTaskPaint else taskPaint
            val layout = buildStaticLayout(task.title, paint, taskTextWidth, maxLines = 2)
            task to layout
        }

        if (taskLayouts.isEmpty()) {
            totalHeight += textLineHeight(emptyPaint) + 12f * u
        } else {
            taskLayouts.forEachIndexed { idx, (_, layout) ->
                val rowH = max(layout.height.toFloat(), checkboxSize)
                totalHeight += rowH
                if (idx < taskLayouts.lastIndex) {
                    totalHeight += itemGap
                }
            }
        }

        if (overflowCount > 0) {
            totalHeight += 26f * u + textLineHeight(morePaint)
        }

        totalHeight += cardPadBottom

        // Compute top Y keeping generous safe margins for status bar / lock clock & dock
        val minTopSafe = safeH * 0.14f
        val maxBottomSafe = safeH * 0.89f
        val availableCenterY = safeH * settings.position.anchorFraction
        var cardTop = availableCenterY - totalHeight * 0.36f
        if (cardTop < minTopSafe) cardTop = minTopSafe
        if (cardTop + totalHeight > maxBottomSafe) {
            cardTop = (maxBottomSafe - totalHeight).coerceAtLeast(minTopSafe * 0.7f)
        }

        val cardRect = RectF(
            horizontalMargin,
            cardTop,
            safeW - horizontalMargin,
            cardTop + totalHeight
        )

        // 2. Draw optional calm scrim backdrop
        when (settings.scrimStyle) {
            ScrimStyle.NONE -> Unit
            ScrimStyle.VEIL -> {
                val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(template.scrimColor, if (template.isDark) 92 else 118)
                }
                canvas.drawRoundRect(cardRect, 40f * u, 40f * u, veilPaint)
            }
            ScrimStyle.CARD -> {
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(template.scrimColor, if (template.isDark) 172 else 198)
                }
                canvas.drawRoundRect(cardRect, 44f * u, 44f * u, cardPaint)

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.8f * u
                    color = withAlpha(template.accentColor, if (template.isDark) 75 else 55)
                }
                canvas.drawRoundRect(cardRect, 44f * u, 44f * u, borderPaint)
            }
        }

        // 3. Draw header content
        var cursorY = cardTop + cardPadTop

        if (dateText.isNotEmpty()) {
            val fm = datePaint.fontMetrics
            canvas.drawText(dateText, contentLeft, cursorY - fm.ascent, datePaint)
            cursorY += textLineHeight(datePaint) + 10f * u
        }

        if (headingText.isNotEmpty()) {
            val fm = headingPaint.fontMetrics
            canvas.drawText(headingText, contentLeft, cursorY - fm.ascent, headingPaint)
            cursorY += textLineHeight(headingPaint) + 12f * u
        }

        if (settings.showProgress && totalCount > 0) {
            val progressText = "$doneCount of $totalCount completed"
            val fm = progressPaint.fontMetrics
            canvas.drawText(progressText, contentLeft, cursorY - fm.ascent, progressPaint)
            cursorY += textLineHeight(progressPaint) + 10f * u

            // Ultra-refined thin progress bar
            val trackH = 6f * u
            val trackRect = RectF(contentLeft, cursorY, contentRight, cursorY + trackH)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(template.accentColor, if (template.isDark) 62 else 46)
            }
            canvas.drawRoundRect(trackRect, trackH / 2f, trackH / 2f, trackPaint)

            val ratio = (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
            if (ratio > 0f) {
                val fillRight = contentLeft + (contentRight - contentLeft) * ratio
                val fillRect = RectF(contentLeft, cursorY, fillRight, cursorY + trackH)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = template.accentColor
                }
                canvas.drawRoundRect(fillRect, trackH / 2f, trackH / 2f, fillPaint)
            }
            cursorY += trackH + 28f * u
        } else if (dateText.isNotEmpty() || headingText.isNotEmpty()) {
            cursorY += 22f * u
        }

        if (dateText.isNotEmpty() || headingText.isNotEmpty() || (settings.showProgress && totalCount > 0)) {
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(template.accentColor, if (template.isDark) 70 else 50)
                strokeWidth = 1.6f * u
            }
            canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, dividerPaint)
            cursorY += 24f * u
        }

        // 4. Draw tasks
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.8f * u * fontScale
            color = template.checkboxBorderColor
        }
        val checkedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = template.accentColor
        }
        val checkMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 3.2f * u * fontScale
            color = if (template.isDark) 0xFF1A1D1B.toInt() else 0xFFFFFFFF.toInt()
        }
        val priorityDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = template.highPriorityColor
        }

        if (taskLayouts.isEmpty()) {
            val emptyMessage = if (totalCount > 0 && !settings.showCompleted) {
                "All tasks completed."
            } else {
                "A calm, clear day."
            }
            val fm = emptyPaint.fontMetrics
            canvas.drawText(emptyMessage, contentLeft, cursorY - fm.ascent, emptyPaint)
            cursorY += textLineHeight(emptyPaint)
        } else {
            taskLayouts.forEachIndexed { idx, (task, layout) ->
                val rowH = max(layout.height.toFloat(), checkboxSize)
                val firstLineCenterY = cursorY + min(layout.getLineBottom(0) - layout.getLineTop(0), checkboxSize.roundToInt() + 14) / 2f
                val cx = contentLeft + checkboxSize / 2f
                val radius = checkboxSize / 2f

                if (task.isDone) {
                    canvas.drawCircle(cx, firstLineCenterY, radius, checkedFillPaint)
                    val s = radius * 0.48f
                    canvas.drawLine(cx - s, firstLineCenterY + s * 0.05f, cx - s * 0.18f, firstLineCenterY + s * 0.78f, checkMarkPaint)
                    canvas.drawLine(cx - s * 0.18f, firstLineCenterY + s * 0.78f, cx + s * 1.05f, firstLineCenterY - s * 0.62f, checkMarkPaint)
                } else {
                    if (task.priority == TaskPriority.HIGH) {
                        val highRing = Paint(circlePaint).apply {
                            color = template.highPriorityColor
                        }
                        canvas.drawCircle(cx, firstLineCenterY, radius, highRing)
                    } else {
                        canvas.drawCircle(cx, firstLineCenterY, radius, circlePaint)
                    }
                }

                // Task text
                canvas.save()
                val textTop = if (layout.height < checkboxSize) {
                    cursorY + (checkboxSize - layout.height) / 2f
                } else {
                    cursorY
                }
                canvas.translate(contentLeft + checkboxSize + checkboxGap, textTop)
                layout.draw(canvas)
                canvas.restore()

                // Subtle priority indicator dot on the right for active HIGH priority tasks
                if (!task.isDone && task.priority == TaskPriority.HIGH) {
                    canvas.drawCircle(contentRight - 6f * u, firstLineCenterY, 5.5f * u, priorityDotPaint)
                }

                cursorY += rowH
                if (idx < taskLayouts.lastIndex) {
                    cursorY += itemGap
                }
            }
        }

        if (overflowCount > 0) {
            cursorY += 26f * u
            val moreText = "+$overflowCount more in StillList"
            val fm = morePaint.fontMetrics
            canvas.drawText(moreText, contentLeft, cursorY - fm.ascent, morePaint)
        }

        return outBitmap
    }

    private fun loadBackgroundBitmap(
        context: Context,
        template: WallpaperTemplate,
        settings: WallpaperSettings,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        if (settings.templateId == TemplateCatalog.CUSTOM_ID && !settings.customImageUri.isNullOrBlank()) {
            val uri = Uri.parse(settings.customImageUri)
            val decoded = decodeSampledFromUri(context, uri, reqWidth, reqHeight)
            if (decoded != null) return decoded
        }
        return decodeSampledFromResource(context, template.drawableRes, reqWidth, reqHeight)
    }

    private fun decodeSampledFromResource(
        context: Context,
        resId: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledFromUri(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, targetW: Int, targetH: Int) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val scale = max(targetW / srcW, targetH / srcH)
        val dx = (targetW - srcW * scale) * 0.5f
        val dy = (targetH - srcH * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(bitmap, matrix, paint)
    }

    @Suppress("DEPRECATION")
    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        maxLines: Int
    ): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.16f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build()
        } else {
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.16f, 2f, false)
        }
    }

    private fun textLineHeight(paint: TextPaint): Float {
        val fm = paint.fontMetrics
        return fm.descent - fm.ascent
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    /** Unused helper kept tidy for quick dimension checks */
    @Suppress("unused")
    fun measureBounds(text: String, paint: Paint): Rect {
        val r = Rect()
        paint.getTextBounds(text, 0, text.length, r)
        return r
    }
}
