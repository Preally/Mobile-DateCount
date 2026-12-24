package com.preally.yeargrid

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class YearGridWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = YearGridEngine()

    private inner class YearGridEngine : Engine() {

        private val handler = Handler(Looper.getMainLooper())
        private var isVisible = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0

        private var staticCache: Bitmap? = null
        private var cachedDateKey = ""

        // Computed layout coordinates (recalculated whenever cache rebuilds)
        private var originX = 0f
        private var contentWidth = 0f
        private var dynamicTopY = 0f
        private var barY = 0f
        private var barHeight = 0f
        private var labelSize = 0f
        private var clockSize = 0f
        private var countdownSize = 0f
        private var percentSize = 0f

        // Reusable paints (allocated once, zero GC churn every second)
        private val bgColor = Color.parseColor("#121212")
        private val pastColor = Color.parseColor("#4ADE80")
        private val todayColor = Color.parseColor("#FACC15")
        private val futureColor = Color.parseColor("#27272A")
        private val textPrimary = Color.parseColor("#E4E4E7")
        private val textClock = Color.parseColor("#F4F4F5")
        private val textMuted = Color.parseColor("#A1A1AA")
        private val textDim = Color.parseColor("#71717A")
        private val textTick = Color.parseColor("#52525B")

        private val thaiDays = arrayOf("อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส.")
        private val thaiMonths = arrayOf(
            "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
            "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
        )

        private val normalTypeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        private val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        private val tickMonoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            fontFeatureSettings = "tnum"
        }
        private val rectF = RectF()
        private val clipPath = Path()
        private var barShader: LinearGradient? = null

        private val tickRunnable = object : Runnable {
            override fun run() {
                if (!isVisible) return
                drawFrame()
                scheduleNextTick()
            }
        }

        init {
            setTouchEventsEnabled(false)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            isVisible = visible
            if (visible) {
                handler.removeCallbacks(tickRunnable)
                drawFrame()
                scheduleNextTick()
            } else {
                handler.removeCallbacks(tickRunnable)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (width <= 0 || height <= 0) return
            surfaceWidth = width
            surfaceHeight = height
            cachedDateKey = "" // Force static cache rebuild for new dimensions.
            if (isVisible) {
                drawFrame()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            isVisible = false
            handler.removeCallbacks(tickRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isVisible = false
            handler.removeCallbacks(tickRunnable)
            staticCache?.recycle()
            staticCache = null
            super.onDestroy()
        }

        private fun scheduleNextTick() {
            handler.removeCallbacks(tickRunnable)
            if (!isVisible) return
            val ms = System.currentTimeMillis() % 1000L
            val delay = max(50L, 1015L - ms)
            handler.postDelayed(tickRunnable, delay)
        }

        private fun drawFrame() {
            val w = surfaceWidth
            val h = surfaceHeight
            if (w <= 0 || h <= 0) return

            val now = Calendar.getInstance()
            val dateKey = "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}"
            if (staticCache == null || cachedDateKey != dateKey || staticCache?.width != w || staticCache?.height != h) {
                rebuildStaticCache(w, h, now)
                cachedDateKey = dateKey
            }

            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    staticCache?.let { cache ->
                        canvas.drawBitmap(cache, 0f, 0f, null)
                    } ?: canvas.drawColor(bgColor)

                    drawDynamicSection(canvas, now)
                }
            } catch (_: Exception) {
                // Ignore transient surface errors during rotation or screen-off transitions.
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {
                        // Surface may have already been destroyed.
                    }
                }
            }
        }

        private fun rebuildStaticCache(w: Int, h: Int, now: Calendar) {
            staticCache?.recycle()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)

            // 1. Matte dark background with subtle ambient radial glow
            c.drawColor(bgColor)
            paint.shader = RadialGradient(
                w * 0.5f, h * 0.36f, max(w, h) * 0.52f,
                Color.argb(12, 250, 204, 21),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null

            val isPortrait = h >= w
            val cols = if (isPortrait) 20 else 25
            val sidePad = w * (if (isPortrait) 0.08f else 0.18f)
            contentWidth = min(w - sidePad * 2f, if (isPortrait) w * 0.86f else h * 0.96f)
            originX = (w - contentWidth) * 0.5f

            val gap = contentWidth * (if (isPortrait) 0.011f else 0.010f)
            val boxSize = (contentWidth - gap * (cols - 1)) / cols
            val pitch = boxSize + gap
            val boxRadius = max(2f, boxSize * 0.19f)

            val year = now.get(Calendar.YEAR)
            val totalDays = now.getActualMaximum(Calendar.DAY_OF_YEAR)
            val currentDay = now.get(Calendar.DAY_OF_YEAR)
            val remainingDays = totalDays - currentDay
            val yearPct = (currentDay.toDouble() / totalDays.toDouble()) * 100.0
            val rows = ceil(totalDays.toDouble() / cols).toInt()
            val gridHeight = rows * boxSize + (rows - 1) * gap

            // Proportional typography scaled from contentWidth so every DPI looks razor sharp.
            val titleSize = contentWidth * (if (isPortrait) 0.084f else 0.048f)
            val subtitleSize = contentWidth * (if (isPortrait) 0.036f else 0.022f)
            labelSize = contentWidth * (if (isPortrait) 0.032f else 0.019f)
            clockSize = contentWidth * (if (isPortrait) 0.086f else 0.062f)
            countdownSize = contentWidth * (if (isPortrait) 0.062f else 0.045f)
            percentSize = contentWidth * (if (isPortrait) 0.034f else 0.020f)
            val tickSize = contentWidth * (if (isPortrait) 0.028f else 0.016f)
            val legendSize = contentWidth * (if (isPortrait) 0.030f else 0.018f)

            barHeight = max(8f, contentWidth * (if (isPortrait) 0.036f else 0.020f))

            val headerGap = contentWidth * 0.022f
            val gapAfterHeader = contentWidth * (if (isPortrait) 0.064f else 0.038f)
            val gapBeforeDivider = contentWidth * (if (isPortrait) 0.072f else 0.048f)
            val gapAfterDivider = contentWidth * (if (isPortrait) 0.056f else 0.036f)
            val clockBlockHeight = labelSize * 1.45f + clockSize * 1.05f
            val gapBeforeBar = contentWidth * (if (isPortrait) 0.056f else 0.032f)
            val barLabelGap = labelSize * 1.65f
            val rulerGap = tickSize * 1.75f
            val gapBeforeLegend = contentWidth * (if (isPortrait) 0.064f else 0.038f)
            val legendHeight = legendSize * 1.4f

            val totalHeight =
                titleSize + headerGap + subtitleSize + gapAfterHeader +
                    gridHeight +
                    gapBeforeDivider + 1.5f + gapAfterDivider +
                    clockBlockHeight + gapBeforeBar +
                    barLabelGap + barHeight + rulerGap +
                    gapBeforeLegend + legendHeight

            // Slightly above geometric center on portrait phones to clear bottom dock & nav bar.
            val targetCenterY = h * (if (isPortrait) 0.485f else 0.50f)
            val minTop = h * 0.07f
            var y = max(minTop, targetCenterY - totalHeight * 0.5f)

            // 2. Header
            textPaint.typeface = boldTypeface
            textPaint.textSize = titleSize
            textPaint.letterSpacing = 0.08f
            textPaint.color = textPrimary
            textPaint.textAlign = Paint.Align.CENTER
            val titleBaseline = y - textPaint.fontMetrics.ascent
            c.drawText("YEAR $year", originX + contentWidth * 0.5f, titleBaseline, textPaint)

            textPaint.typeface = normalTypeface
            textPaint.textSize = subtitleSize
            textPaint.letterSpacing = 0f
            textPaint.color = textMuted
            val statsBaseline = y + titleSize + headerGap - textPaint.fontMetrics.ascent
            val stats = String.format(
                Locale.US,
                "วันที่ %d / %d · ผ่านไปแล้ว %.1f%% · เหลืออีก %d วัน",
                currentDay, totalDays, yearPct, remainingDays
            )
            c.drawText(stats, originX + contentWidth * 0.5f, statsBaseline, textPaint)

            y += titleSize + headerGap + subtitleSize + gapAfterHeader

            // 3. Year Grid
            var todayX = 0f
            var todayY = 0f
            paint.style = Paint.Style.FILL
            for (i in 1..totalDays) {
                val r = (i - 1) / cols
                val col = (i - 1) % cols
                val bx = originX + col * pitch
                val by = y + r * pitch

                if (i == currentDay) {
                    todayX = bx
                    todayY = by
                    continue
                }

                paint.color = if (i < currentDay) pastColor else futureColor
                rectF.set(bx, by, bx + boxSize, by + boxSize)
                c.drawRoundRect(rectF, boxRadius, boxRadius, paint)
            }

            // Soft layered glow around today's cell
            val glowPads = floatArrayOf(boxSize * 0.52f, boxSize * 0.34f, boxSize * 0.19f, boxSize * 0.09f)
            val glowAlphas = intArrayOf(18, 34, 58, 95)
            for (k in glowPads.indices) {
                val p = glowPads[k]
                paint.color = Color.argb(glowAlphas[k], 250, 204, 21)
                rectF.set(todayX - p, todayY - p, todayX + boxSize + p, todayY + boxSize + p)
                c.drawRoundRect(rectF, boxRadius + p * 0.6f, boxRadius + p * 0.6f, paint)
            }
            paint.color = todayColor
            rectF.set(todayX, todayY, todayX + boxSize, todayY + boxSize)
            c.drawRoundRect(rectF, boxRadius, boxRadius, paint)

            y += gridHeight + gapBeforeDivider

            // 4. Divider line
            paint.color = futureColor
            val divThickness = max(1f, h * 0.001f)
            c.drawRect(originX, y, originX + contentWidth, y + divThickness, paint)
            y += divThickness + gapAfterDivider

            // Save coordinates for dynamic section
            dynamicTopY = y
            barY = dynamicTopY + clockBlockHeight + gapBeforeBar + barLabelGap

            // Prepare gradient shader for 24h bar
            barShader = LinearGradient(
                originX, barY, originX + contentWidth, barY,
                pastColor, todayColor, Shader.TileMode.CLAMP
            )

            // 5. Ruler labels (00:00 .. 24:00)
            tickMonoPaint.textSize = tickSize
            tickMonoPaint.color = textTick
            val rulerBaseline = barY + barHeight + tickSize * 0.6f - tickMonoPaint.fontMetrics.ascent
            tickMonoPaint.textAlign = Paint.Align.LEFT
            c.drawText("00:00", originX, rulerBaseline, tickMonoPaint)
            tickMonoPaint.textAlign = Paint.Align.CENTER
            c.drawText("06:00", originX + contentWidth * 0.25f, rulerBaseline, tickMonoPaint)
            c.drawText("12:00", originX + contentWidth * 0.50f, rulerBaseline, tickMonoPaint)
            c.drawText("18:00", originX + contentWidth * 0.75f, rulerBaseline, tickMonoPaint)
            tickMonoPaint.textAlign = Paint.Align.RIGHT
            c.drawText("24:00", originX + contentWidth, rulerBaseline, tickMonoPaint)

            // 6. Legend
            val legendTopY = barY + barHeight + rulerGap + gapBeforeLegend
            drawLegend(c, legendTopY, legendSize)

            staticCache = bmp
        }

        private fun drawLegend(c: Canvas, topY: Float, textSize: Float) {
            val items = arrayOf(
                pastColor to "ผ่านไปแล้ว",
                todayColor to "วันนี้",
                futureColor to "วันที่เหลือ"
            )
            textPaint.typeface = normalTypeface
            textPaint.textSize = textSize
            textPaint.letterSpacing = 0f
            textPaint.textAlign = Paint.Align.LEFT

            val swatch = textSize * 0.85f
            val swatchGap = textSize * 0.5f
            val itemGap = textSize * 1.55f

            val widths = items.map { textPaint.measureText(it.second) }
            val totalW = widths.sum() + items.size * (swatch + swatchGap) + (items.size - 1) * itemGap

            var x = originX + (contentWidth - totalW) * 0.5f
            val baseline = topY - textPaint.fontMetrics.ascent
            val swatchTop = baseline + textPaint.fontMetrics.ascent * 0.82f

            textPaint.color = textDim
            for (i in items.indices) {
                paint.color = items[i].first
                rectF.set(x, swatchTop, x + swatch, swatchTop + swatch)
                c.drawRoundRect(rectF, swatch * 0.24f, swatch * 0.24f, paint)
                c.drawText(items[i].second, x + swatch + swatchGap, baseline, textPaint)
                x += swatch + swatchGap + widths[i] + itemGap
            }
        }

        private fun drawDynamicSection(c: Canvas, now: Calendar) {
            val h = now.get(Calendar.HOUR_OF_DAY)
            val m = now.get(Calendar.MINUTE)
            val s = now.get(Calendar.SECOND)
            val ms = now.get(Calendar.MILLISECOND)
            val thaiYear = now.get(Calendar.YEAR) + 543
            val dayName = thaiDays[now.get(Calendar.DAY_OF_WEEK) - 1]
            val monthName = thaiMonths[now.get(Calendar.MONTH)]
            val thaiDate = "$dayName ${now.get(Calendar.DAY_OF_MONTH)} $monthName $thaiYear"

            val clockStr = String.format(Locale.US, "%02d:%02d:%02d", h, m, s)

            val elapsedSec = h * 3600.0 + m * 60.0 + s + ms / 1000.0
            val remainingWhole = ceil(max(0.0, 86400.0 - elapsedSec)).toInt()
            val countdownStr = if (remainingWhole >= 86400) {
                "24:00:00"
            } else {
                val rh = remainingWhole / 3600
                val rm = (remainingWhole % 3600) / 60
                val rs = remainingWhole % 60
                String.format(Locale.US, "%02d:%02d:%02d", rh, rm, rs)
            }

            val dayFraction = (elapsedSec / 86400.0).coerceIn(0.0, 1.0)
            val dayPctStr = String.format(Locale.US, "%.2f%%", dayFraction * 100.0)

            // Left: Thai Date + Current Time
            textPaint.typeface = normalTypeface
            textPaint.textSize = labelSize
            textPaint.letterSpacing = 0f
            textPaint.color = textMuted
            textPaint.textAlign = Paint.Align.LEFT
            val labelBaseline = dynamicTopY - textPaint.fontMetrics.ascent
            c.drawText(thaiDate, originX, labelBaseline, textPaint)

            monoPaint.textSize = clockSize
            monoPaint.color = textClock
            monoPaint.textAlign = Paint.Align.LEFT
            val sharedBaseline = labelBaseline + labelSize * 0.45f - monoPaint.fontMetrics.ascent
            c.drawText(clockStr, originX, sharedBaseline, monoPaint)

            // Right: Countdown label + yellow countdown (bottom-aligned baseline with clock!)
            textPaint.textAlign = Paint.Align.RIGHT
            monoPaint.textSize = countdownSize
            val countdownLabelBaseline = sharedBaseline + monoPaint.fontMetrics.ascent - labelSize * 0.45f
            c.drawText("เหลืออีกก่อนหมดวัน", originX + contentWidth, countdownLabelBaseline, textPaint)

            monoPaint.color = todayColor
            monoPaint.textAlign = Paint.Align.RIGHT
            c.drawText(countdownStr, originX + contentWidth, sharedBaseline, monoPaint)

            // Bar labels
            val barLabelBaseline = barY - labelSize * 0.55f
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = textMuted
            c.drawText("ความคืบหน้าของวัน (24 ชม.)", originX, barLabelBaseline, textPaint)

            monoPaint.textSize = percentSize
            monoPaint.color = pastColor
            monoPaint.textAlign = Paint.Align.RIGHT
            c.drawText(dayPctStr, originX + contentWidth, barLabelBaseline, monoPaint)

            // 24h capsule bar track
            val radius = barHeight * 0.5f
            paint.shader = null
            paint.color = futureColor
            rectF.set(originX, barY, originX + contentWidth, barY + barHeight)
            c.drawRoundRect(rectF, radius, radius, paint)

            // 24h capsule bar fill clipped cleanly to rounded track
            val fillWidth = (contentWidth * dayFraction).toFloat()
            if (fillWidth > 1f) {
                val save = c.save()
                clipPath.reset()
                clipPath.addRoundRect(rectF, radius, radius, Path.Direction.CW)
                c.clipPath(clipPath)

                paint.shader = barShader
                val capRadius = min(radius, fillWidth * 0.5f)
                rectF.set(originX, barY, originX + fillWidth, barY + barHeight)
                c.drawRoundRect(rectF, capRadius, capRadius, paint)
                paint.shader = null
                c.restoreToCount(save)
            }

            // Subtle quarter-day guide ticks (6h / 12h / 18h)
            paint.color = Color.argb(110, 18, 18, 18)
            val tickW = max(2f, contentWidth * 0.003f)
            for (q in 1..3) {
                val tx = originX + contentWidth * (q * 0.25f)
                c.drawRect(tx - tickW * 0.5f, barY + barHeight * 0.14f, tx + tickW * 0.5f, barY + barHeight * 0.86f, paint)
            }
        }
    }
}
