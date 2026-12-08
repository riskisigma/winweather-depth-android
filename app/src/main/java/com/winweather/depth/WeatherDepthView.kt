package com.winweather.depth

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.*
import kotlin.random.Random

class WeatherDepthView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var currentScene = "cloudy_day"
    private var prevScene = "cloudy_day"
    private var sceneBlend = 1f

    private var tempText = "29°"
    private var conditionText = "Cerah Berawan"
    private var feelsText = "Terasa 32°"
    private var hiLoText = "T: 32°   R: 24°"

    private var phase = 0f
    private val clipPath = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private data class Star(val x: Float, val y: Float, val r: Float, val offset: Float)
    private data class RainDrop(var x: Float, var y: Float, val len: Float, val speed: Float, val front: Boolean)

    private val stars = List(42) {
        val rng = Random(100 + it)
        Star(rng.nextFloat(), rng.nextFloat() * 0.65f, 1.5f + rng.nextFloat() * 2.2f, rng.nextFloat() * 6.28f)
    }

    private val raindrops = MutableList(48) {
        val rng = Random(300 + it)
        RainDrop(rng.nextFloat(), rng.nextFloat(), 26f + rng.nextFloat() * 24f, 0.018f + rng.nextFloat() * 0.016f, it % 2 == 0)
    }

    private var lightningAlpha = 0f
    private var lightningCooldown = 2.6f

    private val frameTicker = object : Runnable {
        override fun run() {
            phase += 0.016f
            if (currentScene == "rain" || currentScene == "storm") {
                for (d in raindrops) {
                    val mult = if (d.front) 1.2f else 0.8f
                    d.x -= d.speed * 0.25f * mult
                    d.y += d.speed * mult
                    if (d.y > 1.08f) {
                        d.y = -0.06f
                        d.x = Random.nextFloat() * 1.15f
                    }
                }
            }
            if (currentScene == "storm") {
                lightningCooldown -= 0.016f
                if (lightningCooldown <= 0f) {
                    lightningAlpha = 0.85f
                    lightningCooldown = 3.5f + Random.nextFloat() * 3.5f
                } else if (lightningAlpha > 0f) {
                    lightningAlpha = max(0f, lightningAlpha - 0.04f)
                }
            }
            invalidate()
            postDelayed(this, 16L)
        }
    }

    init {
        post(frameTicker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frameTicker)
        super.onDetachedFromWindow()
    }

    fun updateState(scene: String, temp: String, cond: String, feels: String, hiLo: String) {
        if (scene != currentScene) {
            prevScene = currentScene
            currentScene = scene
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 550L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    sceneBlend = it.animatedValue as Float
                }
                start()
            }
        }
        tempText = temp
        conditionText = cond
        feelsText = feels
        hiLoText = hiLo
        invalidate()
    }

    private fun paletteFor(scene: String): IntArray {
        return when (scene) {
            "clear_day" -> intArrayOf(Color.rgb(22, 82, 148), Color.rgb(48, 122, 190), Color.rgb(24, 38, 58))
            "rain" -> intArrayOf(Color.rgb(23, 32, 44), Color.rgb(36, 48, 64), Color.rgb(17, 23, 33))
            "storm" -> intArrayOf(Color.rgb(16, 20, 30), Color.rgb(27, 34, 48), Color.rgb(14, 18, 28))
            "clear_night" -> intArrayOf(Color.rgb(8, 13, 26), Color.rgb(16, 26, 46), Color.rgb(12, 18, 30))
            "cloudy_night" -> intArrayOf(Color.rgb(14, 20, 34), Color.rgb(24, 34, 52), Color.rgb(14, 20, 32))
            else -> intArrayOf(Color.rgb(48, 68, 92), Color.rgb(72, 94, 120), Color.rgb(22, 30, 42))
        }
    }

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        return Color.rgb(r, g, b)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val radius = 22f * resources.displayMetrics.density
        clipPath.reset()
        clipPath.addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)

        val pFrom = paletteFor(prevScene)
        val pTo = paletteFor(currentScene)
        val skyColors = intArrayOf(
            lerpColor(pFrom[0], pTo[0], sceneBlend),
            lerpColor(pFrom[1], pTo[1], sceneBlend),
            lerpColor(pFrom[2], pTo[2], sceneBlend)
        )

        paint.shader = LinearGradient(0f, 0f, w * 0.2f, h, skyColors, floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        val breath = 0.5f + 0.5f * sin(phase * 1.25f)

        // Back layer: Sun / Moon / Stars
        if (currentScene == "clear_day" || currentScene == "cloudy_day") {
            val sx = w * 0.78f + sin(phase * 0.5f) * 6f
            val sy = h * 0.24f + cos(phase * 0.4f) * 4f
            val glowR = (if (currentScene == "clear_day") 165f else 110f) * resources.displayMetrics.density * 0.55f
            paint.shader = RadialGradient(
                sx, sy, glowR,
                intArrayOf(Color.argb(175, 255, 245, 205), Color.argb(60, 255, 220, 140), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(sx, sy, glowR, paint)
            paint.shader = null

            if (currentScene == "clear_day") {
                paint.color = Color.rgb(255, 244, 198)
                canvas.drawCircle(sx, sy, 24f * resources.displayMetrics.density, paint)
            }
        } else if (currentScene == "clear_night" || currentScene == "cloudy_night") {
            for (s in stars) {
                val alpha = (110 + 125 * (0.5f + 0.5f * sin(phase * 2.4f + s.offset))).toInt()
                paint.color = Color.argb(alpha, 226, 238, 255)
                canvas.drawCircle(s.x * w, s.y * h, s.r, paint)
            }
            val mx = w * 0.78f
            val my = h * 0.23f
            paint.shader = RadialGradient(
                mx, my, 75f * resources.displayMetrics.density,
                intArrayOf(Color.argb(95, 200, 224, 255), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(mx, my, 75f * resources.displayMetrics.density, paint)
            paint.shader = null

            paint.color = Color.rgb(236, 242, 252)
            canvas.drawCircle(mx, my, 20f * resources.displayMetrics.density, paint)
        }

        // Middle Layer: Hero Temperature
        val density = resources.displayMetrics.density
        textPaint.color = Color.argb(248, 248, 251, 255)
        textPaint.textSize = 68f * density
        textPaint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        val tempY = 84f * density + (breath - 0.5f) * 4f
        canvas.drawText(tempText, 22f * density, tempY, textPaint)

        // Front Layer: Volumetric Clouds & Rain
        if (currentScene == "cloudy_day" || currentScene == "cloudy_night" || currentScene == "rain" || currentScene == "storm") {
            val isDark = currentScene == "rain" || currentScene == "storm" || currentScene == "cloudy_night"
            val drift1 = sin(phase * 0.55f) * 14f * density
            val drift2 = cos(phase * 0.45f) * 12f * density
            drawSoftCloud(canvas, w * 0.28f + drift1, h * 0.48f, 1.0f, isDark)
            drawSoftCloud(canvas, w * 0.64f - drift2, h * 0.45f, 1.12f, isDark)
        }

        if (currentScene == "rain" || currentScene == "storm") {
            paint.strokeWidth = 1.6f * density
            paint.strokeCap = Paint.Cap.ROUND
            for (d in raindrops) {
                val rx = d.x * w
                val ry = d.y * h
                paint.color = Color.argb(if (d.front) 135 else 60, 196, 224, 255)
                canvas.drawLine(rx, ry, rx - d.len * 0.25f, ry + d.len, paint)
            }
        }

        if (currentScene == "storm" && lightningAlpha > 0.02f) {
            paint.color = Color.argb((lightningAlpha * 70).toInt(), 210, 228, 255)
            canvas.drawRect(0f, 0f, w, h, paint)
        }

        // Bottom Editorial Metadata
        paint.shader = LinearGradient(
            0f, h * 0.58f, 0f, h,
            intArrayOf(Color.TRANSPARENT, Color.argb(235, 14, 19, 28)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, h * 0.58f, w, h, paint)
        paint.shader = null

        textPaint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textPaint.textSize = 16f * density
        textPaint.color = Color.rgb(245, 248, 255)
        canvas.drawText(conditionText, 22f * density, h - 42f * density, textPaint)

        textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textPaint.textSize = 13f * density
        textPaint.color = Color.argb(200, 210, 222, 240)
        canvas.drawText(feelsText, 22f * density, h - 20f * density, textPaint)

        val hiLoW = textPaint.measureText(hiLoText)
        canvas.drawText(hiLoText, w - 22f * density - hiLoW, h - 20f * density, textPaint)

        canvas.restore()
    }

    private fun drawSoftCloud(canvas: Canvas, cx: Float, cy: Float, scale: Float, dark: Boolean) {
        val d = resources.displayMetrics.density * scale
        val cTop = if (dark) Color.argb(215, 62, 74, 94) else Color.argb(228, 245, 249, 255)
        val cBot = if (dark) Color.argb(230, 34, 42, 56) else Color.argb(215, 195, 212, 234)
        paint.shader = LinearGradient(cx, cy - 34f * d, cx, cy + 28f * d, cTop, cBot, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx - 28f * d, cy + 4f * d, 24f * d, paint)
        canvas.drawCircle(cx, cy - 8f * d, 32f * d, paint)
        canvas.drawCircle(cx + 30f * d, cy + 2f * d, 26f * d, paint)
        canvas.drawRoundRect(RectF(cx - 52f * d, cy - 4f * d, cx + 56f * d, cy + 26f * d), 18f * d, 18f * d, paint)
        paint.shader = null
    }
}
