package com.example.rapreggae

import android.animation.ValueAnimator
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// =====================================================================
//  Вспомогательные функции
// =====================================================================

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun pc(s: String): Int = Color.parseColor(s)

fun rect(
    ctx: Context, fill: Int, radiusDp: Float,
    stroke: Int = 0, strokeDp: Float = 0f
): GradientDrawable = GradientDrawable().apply {
    val d = ctx.resources.displayMetrics.density
    setColor(fill)
    cornerRadius = radiusDp * d
    if (strokeDp > 0f) setStroke((strokeDp * d).toInt().coerceAtLeast(1), stroke)
}

fun grad(
    ctx: Context, top: Int, bottom: Int, radiusDp: Float,
    stroke: Int = 0, strokeDp: Float = 0f
): GradientDrawable = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)
).apply {
    val d = ctx.resources.displayMetrics.density
    cornerRadius = radiusDp * d
    if (strokeDp > 0f) setStroke((strokeDp * d).toInt().coerceAtLeast(1), stroke)
}

/** Тёмная объёмная клавиша (нажатая выглядит «вдавленной»). */
fun darkKey(
    ctx: Context,
    top: Int = pc("#5C5F63"),
    bottom: Int = pc("#25272A")
): StateListDrawable {
    val normal = grad(ctx, top, bottom, 9f, pc("#0E0F10"), 1.5f)
    val pressed = grad(ctx, bottom, top, 9f, pc("#0E0F10"), 1.5f)
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }
}

// =====================================================================
//  Металл / дерево: градиент + «шлифовка» + фаска + тень
// =====================================================================

class MetalDrawable(
    ctx: Context,
    private val radiusDp: Float,
    private val colors: IntArray,
    private val lineColor: Int,
    private val lineAlpha: Int,
    private val diagonal: Boolean = true
) : Drawable() {

    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun draw(c: Canvas) {
        val b = RectF(bounds)
        val r = radiusDp * d

        p.style = Paint.Style.FILL
        p.shader = if (diagonal)
            LinearGradient(b.left, b.top, b.right, b.bottom, colors, null, Shader.TileMode.CLAMP)
        else
            LinearGradient(b.left, b.top, b.left, b.bottom, colors, null, Shader.TileMode.CLAMP)
        c.drawRoundRect(b, r, r, p)
        p.shader = null

        // Линии шлифовки (металл) или волокон (дерево)
        c.save()
        path.reset()
        path.addRoundRect(b, r, r, Path.Direction.CW)
        c.clipPath(path)
        p.style = Paint.Style.STROKE
        p.strokeWidth = d
        p.color = lineColor
        val rnd = Random(7)
        var y = b.top + 2 * d
        while (y < b.bottom) {
            p.alpha = (lineAlpha * (0.3f + rnd.nextFloat() * 0.7f)).toInt()
            c.drawLine(b.left, y, b.right, y, p)
            y += (1.5f + rnd.nextFloat() * 2.5f) * d
        }
        c.restore()

        // Фаска: свет сверху, тень снизу
        val inset = 1.5f * d
        val b2 = RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.shader = LinearGradient(
            0f, b.top, 0f, b.bottom,
            intArrayOf(0xAAFFFFFF.toInt(), 0x00FFFFFF, 0x00000000, 0x77000000),
            floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(b2, r - inset, r - inset, p)
        p.shader = null

        // Внешний тёмный контур
        val half = 0.75f * d
        p.color = pc("#2B2118")
        p.alpha = 255
        p.strokeWidth = 1.5f * d
        c.drawRoundRect(
            RectF(b.left + half, b.top + half, b.right - half, b.bottom - half), r, r, p
        )
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radiusDp * d)
        outline.alpha = 1f
    }
}

fun alu(ctx: Context, r: Float = 14f) = MetalDrawable(
    ctx, r,
    intArrayOf(pc("#F3F5F7"), pc("#B8BEC5"), pc("#E9ECEF"), pc("#98A0A8"), pc("#D6DBE0")),
    pc("#59616A"), 38
)

fun walnut(ctx: Context, r: Float = 12f) = MetalDrawable(
    ctx, r,
    intArrayOf(pc("#8F5A32"), pc("#6B3F22"), pc("#4E2C16")),
    pc("#1A0E06"), 60, false
)

fun plank(ctx: Context, r: Float = 10f) = MetalDrawable(
    ctx, r,
    intArrayOf(pc("#B07A46"), pc("#7E4C27"), pc("#6A3F20")),
    pc("#1A0E06"), 55, false
)

// =====================================================================
//  Шуруп
// =====================================================================

class ScrewView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val angle = Random.nextFloat() * 180f

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f - d

        p.style = Paint.Style.FILL
        p.color = 0x66000000
        c.drawCircle(cx + 0.8f * d, cy + 1.2f * d, r, p)

        p.shader = RadialGradient(
            cx - r * 0.35f, cy - r * 0.35f, r * 1.5f,
            intArrayOf(pc("#F6F6F6"), pc("#9A9A9A"), pc("#4F4F4F")),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = d
        p.color = pc("#2E2E2E")
        c.drawCircle(cx, cy, r, p)

        c.save()
        c.rotate(angle, cx, cy)
        p.strokeWidth = 1.7f * d
        p.color = pc("#2A2A2A")
        c.drawLine(cx - r * 0.7f, cy, cx + r * 0.7f, cy, p)
        p.strokeWidth = 0.7f * d
        p.color = 0x88FFFFFF.toInt()
        c.drawLine(cx - r * 0.7f, cy + d, cx + r * 0.7f, cy + d, p)
        c.restore()
    }
}

/** Светящийся индикатор станции: корпус утоплен в дерево, LED даёт ореол. */
class LedView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var lit = false
        set(v) { field = v; invalidate() }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) * 0.30f
        p.style = Paint.Style.FILL
        p.color = 0x99000000.toInt()
        c.drawRoundRect(RectF(cx - r - 2 * d, cy - r + 2 * d, cx + r + 2 * d, cy + r + 2 * d), 4 * d, 4 * d, p)
        p.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), pc("#34302B"), pc("#11100F"), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(cx - r - d, cy - r - d, cx + r + d, cy + r + d), 4 * d, 4 * d, p)
        p.shader = null
        if (lit) {
            p.maskFilter = BlurMaskFilter(9 * d, BlurMaskFilter.Blur.NORMAL)
            p.color = 0xFFFF9A2E.toInt()
            c.drawCircle(cx, cy, r * 1.25f, p)
            p.maskFilter = null
            p.shader = RadialGradient(cx - r * .25f, cy - r * .3f, r * 1.4f,
                intArrayOf(pc("#FFF7C2"), pc("#FFB13B"), pc("#C74412")), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
            p.shader = null
        } else {
            p.shader = RadialGradient(cx - r * .25f, cy - r * .3f, r * 1.4f,
                intArrayOf(pc("#766858"), pc("#41372E"), pc("#1A1511")), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
            p.shader = null
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = d
        p.color = if (lit) 0xFFFFD28A.toInt() else 0xFF0E0B08.toInt()
        c.drawCircle(cx, cy, r, p)
    }
}

// =====================================================================
//  Тумблер
// =====================================================================

class ToggleView(ctx: Context, private val n: Int = 2) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var pos = 0
    var onChange: ((Int) -> Unit)? = null

    fun setPosSilently(v: Int) {
        pos = v.coerceIn(0, n - 1)
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                if (e.x in 0f..width.toFloat() && e.y in 0f..height.toFloat()) {
                    pos = (pos + 1) % n
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    invalidate()
                    onChange?.invoke(pos)
                }
                return true
            }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val rr = min(width, height) * 0.34f

        p.style = Paint.Style.FILL
        p.color = 0x55000000
        c.drawCircle(cx + 1.5f * d, cy + 2.5f * d, rr, p)

        // Утопленное посадочное гнездо под алюминиевый тумблер.
        p.color = pc("#24201C")
        c.drawCircle(cx, cy, rr * 1.03f, p)

        p.shader = RadialGradient(
            cx - rr * 0.3f, cy - rr * 0.3f, rr * 1.4f,
            intArrayOf(pc("#F4F4F4"), pc("#A9A9A9"), pc("#6A6A6A")),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, rr, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = pc("#333333")
        c.drawCircle(cx, cy, rr, p)

        p.style = Paint.Style.FILL
        p.color = pc("#1A1A1A")
        c.drawCircle(cx, cy, rr * 0.45f, p)

        val a = Math.toRadians(((pos - (n - 1) / 2f) * (70f / (n - 1))).toDouble())
        val len = min(width, height) * 0.46f
        val ex = cx + sin(a).toFloat() * len
        val ey = cy - cos(a).toFloat() * len

        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 6f * d
        p.color = pc("#262626")
        c.drawLine(cx, cy, ex, ey, p)
        p.strokeWidth = 3.8f * d
        p.color = pc("#D9D9D9")
        c.drawLine(cx, cy, ex, ey, p)

        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            ex - 2 * d, ey - 2 * d, 7 * d,
            intArrayOf(pc("#FFFFFF"), pc("#9A9A9A")), null, Shader.TileMode.CLAMP
        )
        c.drawCircle(ex, ey, 4.8f * d, p)
        p.shader = null
    }
}

// =====================================================================
//  «Ламповое» табло: отдельные газоразрядные лампы с цифрами
// =====================================================================

class NixieView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tfGhost = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val tfLit = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private var text: String = "     "
    private var playing = false
    private var wavePhase = 0f
    private val weights = floatArrayOf(1f, 1f, 1f, 0.55f, 1f)

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setValue(s: String) {
        text = s.padStart(5, ' ').takeLast(5)
        invalidate()
    }

    fun setPlaying(v: Boolean) {
        if (playing != v) {
            playing = v
            invalidate()
        }
    }

    override fun onDraw(c: Canvas) {
        if (playing) {
            wavePhase += 0.12f
            postInvalidateDelayed(45)
        }
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val gap = 4 * d
        val unit = (w - gap * 4) / weights.sum()
        var x = 0f
        for (i in 0 until 5) {
            val tw = unit * weights[i]
            drawTube(c, x, tw, h, text[i], i == 3, d)
            x += tw + gap
        }
    }

    private fun drawTube(c: Canvas, x: Float, tw: Float, h: Float, ch: Char, isDot: Boolean, d: Float) {
        val rect = RectF(x + d, 2 * d, x + tw - d, h - 2 * d)
        val rr = min(tw * 0.45f, 14 * d)

        // Стекло
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            rect.left, 0f, rect.right, 0f,
            intArrayOf(pc("#33291F"), pc("#0C0806"), pc("#1D1610")), null, Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, rr, rr, p)
        p.shader = null

        // Сетка внутри лампы
        c.save()
        val clip = Path()
        clip.addRoundRect(rect, rr, rr, Path.Direction.CW)
        c.clipPath(clip)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.7f * d
        p.color = 0x22FFB066
        var gx = rect.left
        while (gx < rect.right) {
            c.drawLine(gx, rect.top, gx, rect.bottom, p)
            gx += 5 * d
        }
        var gy = rect.top
        while (gy < rect.bottom) {
            c.drawLine(rect.left, gy, rect.right, gy, p)
            gy += 5 * d
        }
        c.restore()

        val glassH = rect.height() * 0.86f
        val cx = rect.centerX()
        val cy = rect.top + glassH / 2f

        // Неактивные «спящие» цифры
        if (!isDot) {
            p.style = Paint.Style.FILL
            p.typeface = tfGhost
            p.textSize = glassH * 0.62f
            p.textAlign = Paint.Align.CENTER
            p.color = 0x55552A10
            c.drawText("8", cx, cy - (p.ascent() + p.descent()) / 2f, p)
        }

        val lit = if (isDot) ch == '.' else ch.isDigit() || ch == '-'
        if (lit) {
            // Свечение и жидкость остаются строго внутри стеклянной колбы.
            c.save()
            val glassClip = Path()
            glassClip.addRoundRect(rect, rr, rr, Path.Direction.CW)
            c.clipPath(glassClip)

            p.style = Paint.Style.FILL
            p.shader = RadialGradient(
                cx, cy, tw * 0.95f,
                0x55E96B1D, 0x00E96B1D, Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, tw * 0.95f, p)
            p.shader = null

            if (playing) {
                val liquidTop = rect.bottom - rect.height() * 0.25f
                val liquid = Path().apply {
                    moveTo(rect.left, rect.bottom)
                    lineTo(rect.left, liquidTop)
                    for (i in 0..8) {
                        val xx = rect.left + rect.width() * i / 8f
                        val yy = liquidTop + sin((wavePhase + i * 0.85f).toDouble()).toFloat() * 1.8f * d
                        lineTo(xx, yy)
                    }
                    lineTo(rect.right, rect.bottom)
                    close()
                }
                p.shader = LinearGradient(0f, liquidTop, 0f, rect.bottom,
                    0x66FF9A38, 0x22A63D12, Shader.TileMode.CLAMP)
                c.drawPath(liquid, p)
                p.shader = null
            }

            if (isDot) {
                val dy = cy + glassH * 0.22f
                p.maskFilter = BlurMaskFilter(7 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#D46B25")
                c.drawCircle(cx, dy, tw * 0.26f, p)
                p.maskFilter = null
                p.color = pc("#F0A05A")
                c.drawCircle(cx, dy, tw * 0.17f, p)
            } else {
                p.typeface = tfLit
                p.textSize = glassH * 0.62f
                p.textAlign = Paint.Align.CENTER
                val by = cy - (p.ascent() + p.descent()) / 2f
                p.maskFilter = BlurMaskFilter(8 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#D46B25")
                c.drawText(ch.toString(), cx, by, p)
                p.maskFilter = null
                p.color = pc("#F0A05A")
                c.drawText(ch.toString(), cx, by, p)
            }
            c.restore()
        }

        // Металлический цоколь
        val baseTop = rect.bottom - rect.height() * 0.14f
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, baseTop, 0f, rect.bottom,
            pc("#A6926C"), pc("#4A3E2C"), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(rect.left, baseTop, rect.right, rect.bottom), 3 * d, 3 * d, p)
        p.shader = null

        // Контур стекла и блик
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = 0xCC8A7258.toInt()
        c.drawRoundRect(rect, rr, rr, p)

        p.style = Paint.Style.FILL
        p.color = 0x44FFFFFF
        c.drawRoundRect(
            RectF(rect.left + 3 * d, rect.top + rr * 0.6f, rect.left + 5.5f * d, rect.bottom - rect.height() * 0.22f),
            2 * d, 2 * d, p
        )
    }
}

// =====================================================================
//  Шкала настройки
// =====================================================================

class DialView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var pos = 0.5f
    private var anim: ValueAnimator? = null

    fun setFrequency(f: Float) {
        val target = ((f - 88f) / 20f).coerceIn(0f, 1f)
        anim?.cancel()
        anim = ValueAnimator.ofFloat(pos, target).apply {
            duration = 450
            addUpdateListener { pos = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val r = RectF(1 * d, 1 * d, w - 1 * d, h - 1 * d)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, pc("#F6E2AC"), pc("#D2A85E"), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, 8 * d, 8 * d, p)
        p.shader = null

        val left = 16 * d
        val right = w - 16 * d
        val baseY = h * 0.66f

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = pc("#3E2A14")
        c.drawLine(left, baseY, right, baseY, p)

        p.textSize = 11 * d
        p.textAlign = Paint.Align.CENTER
        for (i in 0..40) {
            val x = left + (right - left) * i / 40f
            val big = i % 10 == 0
            p.style = Paint.Style.STROKE
            p.color = pc("#3E2A14")
            p.strokeWidth = if (big) 2f * d else 1f * d
            c.drawLine(x, baseY, x, baseY - (if (big) 14 else if (i % 5 == 0) 10 else 6) * d, p)
            if (big) {
                p.style = Paint.Style.FILL
                c.drawText((88 + i / 2).toString(), x, baseY - 20 * d, p)
            }
        }
        p.style = Paint.Style.FILL
        p.textSize = 9 * d
        p.textAlign = Paint.Align.RIGHT
        c.drawText("MHz", right, baseY + 16 * d, p)
        p.textAlign = Paint.Align.LEFT
        c.drawText("VU", left, baseY + 16 * d, p)

        // Стрелка с тенью
        val nx = left + (right - left) * pos
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f * d
        p.color = 0x44000000
        c.drawLine(nx + 2 * d, h * 0.12f + 2 * d, nx + 2 * d, h * 0.9f + 2 * d, p)
        p.color = pc("#D32F2F")
        c.drawLine(nx, h * 0.12f, nx, h * 0.9f, p)
        p.style = Paint.Style.FILL
        c.drawCircle(nx, h * 0.9f, 4 * d, p)

        // Блик стекла
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.5f, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(4 * d, 4 * d, w - 4 * d, h * 0.48f), 6 * d, 6 * d, p)
        p.shader = null

        // Внутренняя тень рамки
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3 * d
        p.color = 0xAA2B1B0C.toInt()
        c.drawRoundRect(r, 8 * d, 8 * d, p)
    }
}

// =====================================================================
//  Маленький стрелочный индикатор в шапке
// =====================================================================

class MeterView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var level = 0.1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val r = RectF(2 * d, 2 * d, w - 2 * d, h - 2 * d)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, pc("#F6E2AC"), pc("#D2A85E"), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, 8 * d, 8 * d, p)
        p.shader = null

        val px = w / 2f
        val py = h * 0.88f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        p.color = pc("#3E2A14")
        for (i in 0..10) {
            val a = Math.toRadians(-140.0 + 100.0 * i / 10.0)
            val r1 = h * 0.52f
            val r2 = h * 0.64f
            c.drawLine(
                px + cos(a).toFloat() * r1, py + sin(a).toFloat() * r1,
                px + cos(a).toFloat() * r2, py + sin(a).toFloat() * r2, p
            )
        }
        p.style = Paint.Style.FILL
        p.textSize = 7.5f * d
        p.textAlign = Paint.Align.LEFT
        c.drawText("SIGNAL", 8 * d, h * 0.93f, p)
        p.textAlign = Paint.Align.RIGHT
        c.drawText("TUNING", w - 8 * d, h * 0.93f, p)

        val a = Math.toRadians(-140.0 + 100.0 * level)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * d
        p.color = pc("#D32F2F")
        c.drawLine(px, py, px + cos(a).toFloat() * h * 0.7f, py + sin(a).toFloat() * h * 0.7f, p)
        p.style = Paint.Style.FILL
        p.color = pc("#2B1B0C")
        c.drawCircle(px, py, 3 * d, p)

        // Блик и рамка
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(5 * d, 5 * d, w - 5 * d, h * 0.45f), 5 * d, 5 * d, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3 * d
        p.color = pc("#2B1B0C")
        c.drawRoundRect(r, 8 * d, 8 * d, p)
    }
}

// =====================================================================
//  Ручка (громкость / настройка)
// =====================================================================

class KnobView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var value = 0.5f
    var onChange: ((Float) -> Unit)? = null
    var onRelease: (() -> Unit)? = null
    private var lastY = 0f

    fun setValueSilently(v: Float) {
        value = v.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                lastY = e.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = lastY - e.y
                lastY = e.y
                val old = value
                value = (value + dy / (130 * d)).coerceIn(0f, 1f)
                if (abs(value - old) > 0.006f) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                invalidate()
                onChange?.invoke(value)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                onRelease?.invoke()
            }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val rad = min(width, height) / 2f * 0.92f

        // Посадочное кольцо утоплено в дерево: тёмная фаска и металлический кант.
        p.style = Paint.Style.FILL
        p.color = 0x77000000
        c.drawCircle(cx + 2 * d, cy + 3 * d, rad * 0.99f, p)
        p.shader = RadialGradient(cx, cy, rad,
            intArrayOf(pc("#6D4525"), pc("#2B180D")), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, rad * 0.96f, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * d
        p.color = pc("#2A160B")
        for (i in 0..10) {
            val a = Math.toRadians(135.0 + 270.0 * i / 10.0)
            val r1 = rad * 0.88f
            val r2 = rad * 1.0f
            c.drawLine(
                cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1,
                cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2, p
            )
        }
        p.strokeWidth = 1f * d
        p.color = 0x99E1B36B.toInt()
        for (i in 0..20) {
            val a = Math.toRadians(135.0 + 270.0 * i / 20.0)
            c.drawLine(cx + cos(a).toFloat() * rad * .86f, cy + sin(a).toFloat() * rad * .86f,
                cx + cos(a).toFloat() * rad * .96f, cy + sin(a).toFloat() * rad * .96f, p)
        }

        // Тень ручки
        p.style = Paint.Style.FILL
        p.color = 0x66000000
        c.drawCircle(cx + 2 * d, cy + 3 * d, rad * 0.84f, p)

        // Основание
        p.color = pc("#1E1208")
        c.drawCircle(cx, cy, rad * 0.82f, p)

        // Холодная алюминиевая шляпка с верхним бликом и боковой фаской.
        p.shader = RadialGradient(
            cx - rad * 0.2f, cy - rad * 0.25f, rad * 0.8f,
            intArrayOf(pc("#FFFFFF"), pc("#C8CDD1"), pc("#747B82"), pc("#30343A")),
            floatArrayOf(0f, 0.38f, 0.72f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, rad * 0.7f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        p.color = 0xAAFFFFFF.toInt()
        c.drawArc(RectF(cx - rad * .64f, cy - rad * .64f, cx + rad * .64f, cy + rad * .64f), 205f, 105f, false, p)

        // Указатель
        val a = Math.toRadians(135.0 + 270.0 * value)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.5f * d
        p.strokeCap = Paint.Cap.ROUND
        p.color = pc("#2B1B0C")
        c.drawLine(
            cx + cos(a).toFloat() * rad * 0.25f, cy + sin(a).toFloat() * rad * 0.25f,
            cx + cos(a).toFloat() * rad * 0.62f, cy + sin(a).toFloat() * rad * 0.62f, p
        )
    }
}

// =====================================================================
//  Запись потока (By TBBG)
//  Пишет поток радиостанции в файл. Если станция передаёт названия
//  песен (ICY-метаданные), запись сама останавливается при смене песни.
// =====================================================================

class StreamRecorder(
    private val ctx: Context,
    private val stationName: String,
    private val url: String,
    private val stopOnSongChange: Boolean,
    private val onTick: (Int) -> Unit,
    private val onDone: (String) -> Unit
) {
    @Volatile private var stopFlag = false
    private val main = Handler(Looper.getMainLooper())

    companion object {
        const val MAX_SECONDS = 1200   // предохранитель: максимум 20 минут
        const val DIR_NAME = "TBBG Radio"
        const val SIGNATURE = "By TBBG"
    }

    fun start() {
        Thread { record() }.start()
    }

    fun stop() {
        stopFlag = true
    }

    private fun safe(s: String): String =
        s.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80)

    private fun open(urlStr: String): HttpURLConnection {
        var u = urlStr
        for (i in 0 until 6) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.setRequestProperty("Icy-MetaData", "1")
            c.setRequestProperty("User-Agent", "TBBG-Radio/1.0")
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.instanceFollowRedirects = false
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw IOException("redirect")
                u = URL(URL(u), loc).toString()
                c.disconnect()
            } else {
                return c
            }
        }
        throw IOException("too many redirects")
    }

    private fun parseTitle(meta: String): String? {
        val m = Regex("StreamTitle='(.*?)';").find(meta) ?: return null
        return m.groupValues[1].trim()
    }

    private fun readFully(i: InputStream, b: ByteArray) {
        var off = 0
        while (off < b.size) {
            val n = i.read(b, off, b.size - off)
            if (n < 0) throw IOException("eof")
            off += n
        }
    }

    private fun record() {
        var conn: HttpURLConnection? = null
        var out: OutputStream? = null
        var uri: Uri? = null
        var file: File? = null
        var total = 0L
        var title = ""
        var endedBySong = false
        var ext = "mp3"
        var error: String? = null
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        try {
            val c = open(url)
            conn = c
            val ct = (c.contentType ?: "").lowercase(Locale.US)
            ext = when {
                ct.contains("aac") -> "aac"
                ct.contains("ogg") -> "ogg"
                else -> "mp3"
            }
            val mime = when (ext) {
                "aac" -> "audio/aac"
                "ogg" -> "audio/ogg"
                else -> "audio/mpeg"
            }
            val metaint = c.getHeaderField("icy-metaint")?.toIntOrNull() ?: 0
            val tmpName = "REC_${safe(stationName)}_$stamp.$ext"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, tmpName)
                    put(MediaStore.Audio.Media.MIME_TYPE, mime)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/$DIR_NAME")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val u = ctx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                uri = u
                out = if (u != null) ctx.contentResolver.openOutputStream(u) else null
            } else {
                val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_MUSIC), DIR_NAME)
                dir.mkdirs()
                val f = File(dir, tmpName)
                file = f
                out = FileOutputStream(f)
            }
            val o: OutputStream = out ?: throw IOException("no output")

            val input = BufferedInputStream(c.inputStream, 32768)
            val buf = ByteArray(8192)
            var sinceMeta = 0
            val t0 = SystemClock.elapsedRealtime()
            var lastSec = -1
            var haveTitle = false

            while (!stopFlag) {
                val sec = ((SystemClock.elapsedRealtime() - t0) / 1000).toInt()
                if (sec != lastSec) {
                    lastSec = sec
                    main.post { onTick(sec) }
                }
                if (sec >= MAX_SECONDS) break

                if (metaint > 0) {
                    val n = input.read(buf, 0, min(buf.size, metaint - sinceMeta))
                    if (n < 0) break
                    o.write(buf, 0, n)
                    total += n
                    sinceMeta += n
                    if (sinceMeta >= metaint) {
                        sinceMeta = 0
                        val len = input.read()
                        if (len < 0) break
                        if (len > 0) {
                            val mb = ByteArray(len * 16)
                            readFully(input, mb)
                            val t = parseTitle(String(mb, Charsets.UTF_8))
                            if (t != null && t.isNotEmpty()) {
                                if (!haveTitle) {
                                    title = t
                                    haveTitle = true
                                } else if (t != title && stopOnSongChange) {
                                    endedBySong = true
                                    break
                                }
                            }
                        }
                    }
                } else {
                    val n = input.read(buf)
                    if (n < 0) break
                    o.write(buf, 0, n)
                    total += n
                }
            }
        } catch (e: Exception) {
            error = e.message ?: "ошибка"
        } finally {
            try { out?.flush(); out?.close() } catch (_: Exception) {}
            try { conn?.disconnect() } catch (_: Exception) {}
        }

        val savedUri = uri
        val savedFile = file

        if (total < 100_000) {
            try {
                if (savedUri != null) ctx.contentResolver.delete(savedUri, null, null)
                savedFile?.delete()
            } catch (_: Exception) {}
            val m = if (error != null) "Ошибка записи: $error" else "Запись слишком короткая, не сохранена"
            main.post { onDone(m) }
            return
        }

        val base = if (title.isNotEmpty()) safe(title) else "${safe(stationName)}_$stamp"
        val finalName = "$base [TBBG].$ext"
        try {
            if (savedUri != null) {
                val parts = title.split(" - ", limit = 2)
                val artist = if (parts.size == 2) parts[0].trim() else null
                val song = if (parts.size == 2) parts[1].trim() else title
                val v = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, finalName)
                    if (song.isNotEmpty()) put(MediaStore.Audio.Media.TITLE, song)
                    if (artist != null) put(MediaStore.Audio.Media.ARTIST, artist)
                    put(MediaStore.Audio.Media.ALBUM, "Rap & Reggae Radio · $SIGNATURE")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Audio.Media.IS_PENDING, 0)
                    }
                }
                ctx.contentResolver.update(savedUri, v, null, null)
            } else if (savedFile != null) {
                savedFile.renameTo(File(savedFile.parentFile, finalName))
            }
        } catch (_: Exception) {}

        val where = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Музыка → $DIR_NAME" else "Music/$DIR_NAME"
        val head = if (endedBySong) "Песня закончилась, запись сохранена" else "Запись сохранена"
        main.post { onDone("$head ($where):\n$finalName") }
    }
}

// =====================================================================
//  Главный экран
// =====================================================================

class MainActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var playerManager: PlayerManager
    private val allStations = mutableListOf<Station>()
    private val visible = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var nixie: NixieView
    private lateinit var stationName: TextView
    private lateinit var recLabel: TextView
    private lateinit var dial: DialView
    private lateinit var headerMeter: MeterView
    private lateinit var tuningKnob: KnobView
    private lateinit var volumeKnob: KnobView
    private lateinit var filterToggle: ToggleView
    private lateinit var songStopToggle: ToggleView
    private lateinit var audio: AudioManager

    private lateinit var prevBtn: TextView
    private lateinit var playBtn: TextView
    private lateinit var stopBtn: TextView
    private lateinit var nextBtn: TextView
    private lateinit var recBtn: TextView

    private val filterNames = listOf("ALL", "RAP", "REGGAE")
    private val filterKeys = mutableListOf<TextView>()
    private var filter = "ALL"

    private var selected: Station? = null
    private var playingUrl: String? = null
    private var isPlaying = false

    private var recorder: StreamRecorder? = null
    private var songStop = true
    private var blink = false

    private val handler = Handler(Looper.getMainLooper())
    private val meterTick = object : Runnable {
        override fun run() {
            headerMeter.level = if (isPlaying) 0.3f + Random.nextFloat() * 0.6f else 0.05f
            if (::nixie.isInitialized) nixie.setPlaying(isPlaying)
            blink = !blink
            if (recorder != null) {
                recBtn.setTextColor(if (blink) pc("#FFFFFF") else pc("#FF5252"))
            }
            handler.postDelayed(this, 140)
        }
    }

    private fun lp(
        w: Int, h: Int, weight: Float = 0f,
        l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
    ) = LinearLayout.LayoutParams(w, h, weight).apply { setMargins(l, t, r, b) }

    private fun smallLabel(text: String, size: Float = 11f) = TextView(this).apply {
        this.text = text
        textSize = size
        typeface = Typeface.create("serif", Typeface.BOLD)
        setTextColor(pc("#E6C280"))
        setShadowLayer(2f, 1f, 1f, pc("#2B1608"))
        gravity = Gravity.CENTER
    }

    private fun makeKey(text: String, size: Float, color: Int = pc("#ECEFF1")) = TextView(this).apply {
        this.text = text
        textSize = size
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setTextColor(color)
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        background = darkKey(this@MainActivity)
        elevation = dp(3).toFloat()
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().translationY(dp(2).toFloat()).setDuration(45).start()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().translationY(0f).setDuration(90).start()
                }
            }
            // Не перехватываем событие: TextView сам вызывает OnClickListener.
            false
        }
    }

    /** Панель с четырьмя шурупами по углам и тенью. */
    private fun panel(content: View, bg: Drawable, fill: Boolean = false, elev: Int = 6): FrameLayout {
        val f = FrameLayout(this)
        f.background = bg
        f.elevation = dp(elev).toFloat()
        f.addView(content, FrameLayout.LayoutParams(MATCH, if (fill) MATCH else WRAP))
        val m = dp(5)
        val gravities = intArrayOf(
            Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END
        )
        for (g in gravities) {
            val sp = FrameLayout.LayoutParams(dp(11), dp(11), g)
            sp.setMargins(m, m, m, m)
            f.addView(ScrewView(this), sp)
        }
        return f
    }

    /** Алюминиевая обводка вокруг экрана. */
    private fun bezel(inner: View): FrameLayout {
        val f = FrameLayout(this)
        f.background = alu(this, 12f)
        f.setPadding(dp(5), dp(5), dp(5), dp(5))
        f.elevation = dp(3).toFloat()
        f.addView(inner, FrameLayout.LayoutParams(MATCH, MATCH))
        return f
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val outer = FrameLayout(this).apply {
            setBackgroundColor(pc("#120D09"))
            setPadding(dp(5), dp(7), dp(5), dp(7))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.wood_bg)
            setPadding(dp(13), dp(15), dp(13), dp(13))
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(19).toFloat())
                    outline.alpha = 1f
                }
            }
            elevation = dp(8).toFloat()
        }

        // ---------- Шапка ----------
        val headerContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(16), dp(10))
        }
        val title = TextView(this).apply {
            text = "RAP & REGGAE\nRADIO"
            textSize = 22f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(pc("#F8E4B0"))
            setShadowLayer(3f, 2f, 2f, pc("#2B1608"))
            gravity = Gravity.CENTER
        }
        headerMeter = MeterView(this)
        headerContent.addView(title, lp(0, WRAP, 1f))
        headerContent.addView(headerMeter, lp(dp(96), dp(58)))
        root.addView(panel(headerContent, plank(this)), lp(MATCH, WRAP))

        // ---------- Тюнер (алюминиевая панель) ----------
        val tunerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(14))
        }
        val tunerTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        dial = DialView(this)

        val nixieBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = grad(this@MainActivity, pc("#2A1E14"), pc("#0E0906"), 7f, pc("#000000"), 1.5f)
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        val displayLabel = smallLabel("STATION DISPLAY", 8f)
        nixie = NixieView(this)
        recLabel = TextView(this).apply {
            textSize = 9f
            typeface = Typeface.MONOSPACE
            setTextColor(pc("#FF5252"))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        stationName = TextView(this).apply {
            text = "STANDBY"
            textSize = 9f
            typeface = Typeface.MONOSPACE
            setTextColor(pc("#E6C280"))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        nixieBox.addView(displayLabel)
        nixieBox.addView(nixie, lp(MATCH, 0, 1f, t = dp(2), b = dp(2)))
        nixieBox.addView(recLabel)
        nixieBox.addView(stationName, lp(MATCH, WRAP))

        tunerTop.addView(bezel(dial), lp(0, dp(112), 1.3f))
        tunerTop.addView(bezel(nixieBox), lp(0, dp(112), 1.2f, l = dp(8)))
        tunerContent.addView(tunerTop, lp(MATCH, WRAP))

        val bandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (name in filterNames) {
            val key = makeKey(name, 13f)
            key.setOnClickListener { setFilter(name) }
            filterKeys.add(key)
            bandRow.addView(key, lp(0, dp(38), 1f, l = dp(3), r = dp(3)))
        }
        tunerContent.addView(bandRow, lp(MATCH, WRAP, t = dp(10)))
        root.addView(panel(tunerContent, alu(this, 14f)), lp(MATCH, WRAP, t = dp(10)))

        // ---------- Деревянная панель: станции + ручки + тумблеры ----------
        val middleContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            clipToPadding = false
        }
        adapter = StationAdapter(visible) { station -> selectStation(station, true) }
        recycler.adapter = adapter

        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        volumeKnob = KnobView(this)
        tuningKnob = KnobView(this)
        filterToggle = ToggleView(this, 3)
        songStopToggle = ToggleView(this, 2)

        side.addView(smallLabel("VOLUME"))
        side.addView(volumeKnob, lp(dp(64), dp(64), t = dp(2)))
        side.addView(smallLabel("TUNING"), lp(WRAP, WRAP, t = dp(8)))
        side.addView(tuningKnob, lp(dp(64), dp(64), t = dp(2)))

        val togRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val col1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col1.addView(filterToggle, lp(dp(44), dp(40)))
        col1.addView(smallLabel("BAND", 8f))
        val col2 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col2.addView(songStopToggle, lp(dp(44), dp(40)))
        col2.addView(smallLabel("SONG STOP", 8f))
        togRow.addView(col1, lp(dp(46), WRAP))
        togRow.addView(col2, lp(dp(46), WRAP))
        side.addView(togRow, lp(WRAP, WRAP, t = dp(10)))

        middleContent.addView(recycler, lp(0, MATCH, 1f))
        middleContent.addView(side, lp(dp(96), MATCH, l = dp(4)))
        root.addView(panel(middleContent, walnut(this, 12f), fill = true), lp(MATCH, 0, 1f, t = dp(10)))

        // ---------- Нижняя алюминиевая планка: кнопки + запись + подпись ----------
        val controlsContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val signature = TextView(this).apply {
            text = "by TBBG"
            textSize = 10f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(pc("#3C4249"))
            // Светлая верхняя кромка + тёмная нижняя кромка дают эффект гравировки.
            setShadowLayer(1.2f, 0f, 1f, pc("#FFFFFF"))
            gravity = Gravity.CENTER
        }
        controlsContent.addView(signature, lp(MATCH, WRAP, b = dp(6)))

        val keysRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prevBtn = makeKey("◀◀", 16f)
        playBtn = makeKey("▶", 18f)
        stopBtn = makeKey("■", 18f)
        nextBtn = makeKey("▶▶", 16f)
        recBtn = makeKey("●", 20f, pc("#FF5252"))
        prevBtn.setOnClickListener { step(-1) }
        playBtn.setOnClickListener { onPlay() }
        stopBtn.setOnClickListener { stopPlayback() }
        nextBtn.setOnClickListener { step(1) }
        recBtn.setOnClickListener { onRec() }
        keysRow.addView(prevBtn, lp(0, dp(46), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(playBtn, lp(0, dp(46), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(stopBtn, lp(0, dp(46), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(nextBtn, lp(0, dp(46), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(recBtn, lp(0, dp(46), 1f, l = dp(14), r = dp(3)))
        controlsContent.addView(keysRow, lp(MATCH, WRAP))
        root.addView(panel(controlsContent, alu(this, 14f)), lp(MATCH, WRAP, t = dp(10)))

        // ---------- Ручки и тумблеры ----------
        volumeKnob.onChange = { v ->
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (v * max).roundToInt(), 0)
        }
        tuningKnob.onChange = { v ->
            if (visible.isNotEmpty()) {
                val i = (v * (visible.size - 1)).roundToInt()
                if (visible[i].url != selected?.url) selectStation(visible[i], false, syncKnob = false)
            }
        }
        tuningKnob.onRelease = {
            selected?.let { if (playingUrl != it.url) startPlay(it) }
        }
        filterToggle.onChange = { pos -> setFilter(filterNames[pos]) }
        songStopToggle.setPosSilently(1)
        songStopToggle.onChange = { pos -> songStop = pos == 1 }

        outer.addView(root, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(outer)
        loadStations()
        updateKeys()
        handler.post(meterTick)
    }

    override fun onResume() {
        super.onResume()
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volumeKnob.setValueSilently(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max)
    }

    private fun loadStations() {
        allStations.clear()
        // 10 станций (5 рэп, 5 регги)
        allStations.add(Station("POWER 105.1 (USA)", "https://stream.revma.ihrhls.com/zc1481", "USA", "Rap"))
        allStations.add(Station("SKYROCK (FRANCE)", "https://icecast.skyrock.net/s/rap-rnb", "France", "Rap"))
        allStations.add(Station("HOT 97 (USA)", "https://playerservices.streamtheworld.com/api/livestream-redirect/WQHTFM.mp3", "USA", "Rap"))
        allStations.add(Station("RAP US (GERMANY)", "https://ilm.stream35.radiohost.de/ilm_iloveusonlyrapradio_mp3-192", "Germany", "Rap"))
        allStations.add(Station("PLANET HIPHOP (USA)", "http://listen.mrg.fm:8100/stream", "USA", "Rap"))

        allStations.add(Station("FIP REGGAE (FRANCE)", "http://icecast.radiofrance.fr/fipreggae-midfi.mp3", "France", "Reggae"))
        allStations.add(Station("ZIP FM (JAMAICA)", "http://stream.zipfm.net:8000/zipfm.mp3", "Jamaica", "Reggae"))
        allStations.add(Station("IRIE FM (JAMAICA)", "http://iriefm.net:8000/iriefm.mp3", "Jamaica", "Reggae"))
        allStations.add(Station("RASTAPULS (GERMANY)", "http://radio.rastapuls.com:8000/rastapuls", "Germany", "Reggae"))
        allStations.add(Station("LA GROSSE RADIO (FRANCE)", "http://hd.lagrosseradio.info/lagrosseradio-reggae-192.mp3", "France", "Reggae"))

        setFilter("ALL")
    }

    private fun setFilter(name: String) {
        filter = name
        visible.clear()
        visible.addAll(allStations.filter { name == "ALL" || it.genre.equals(name, ignoreCase = true) })
        adapter.notifyDataSetChanged()
        for (i in filterKeys.indices) {
            val on = filterNames[i] == filter
            filterKeys[i].background =
                if (on) darkKey(this, pc("#FFC95E"), pc("#E8A23C")) else darkKey(this)
            filterKeys[i].setTextColor(if (on) pc("#2B1B0C") else pc("#ECEFF1"))
        }
        filterToggle.setPosSilently(filterNames.indexOf(name))
        selected?.let {
            val idx = visible.indexOfFirst { s -> s.url == it.url }
            if (idx >= 0 && visible.size > 1) tuningKnob.setValueSilently(idx.toFloat() / (visible.size - 1))
        }
    }

    private fun freqOf(s: Station): Float {
        val m = Regex("(\\d{2,3}\\.\\d)").find(s.name)
        if (m != null) return m.value.toFloat()
        val i = allStations.indexOfFirst { it.url == s.url }.coerceAtLeast(0)
        val step = 19.5f / (allStations.size - 1).coerceAtLeast(1)
        return ((88f + i * step) * 10).roundToInt() / 10f
    }

    private fun selectStation(station: Station, play: Boolean, syncKnob: Boolean = true) {
        selected = station
        val f = freqOf(station)
        nixie.setValue(String.format(Locale.US, "%5.1f", f))
        stationName.text = station.name
        dial.setFrequency(f)
        adapter.selected = station
        adapter.notifyDataSetChanged()

        val idx = visible.indexOfFirst { it.url == station.url }
        if (idx >= 0) {
            recycler.scrollToPosition(idx)
            if (syncKnob && visible.size > 1) tuningKnob.setValueSilently(idx.toFloat() / (visible.size - 1))
        }
        if (play) startPlay(station)
    }

    private fun startPlay(station: Station) {
        playerManager.play(station.url)
        playingUrl = station.url
        isPlaying = true
        updateKeys()
    }

    private fun onPlay() {
        val s = selected
        if (s == null) {
            if (visible.isNotEmpty()) selectStation(visible[0], true)
            return
        }
        if (!isPlaying) startPlay(s)
    }

    private fun stopPlayback() {
        if (isPlaying) {
            playerManager.togglePlayPause()
            isPlaying = false
            playingUrl = null
            updateKeys()
        }
    }

    private fun step(dir: Int) {
        if (visible.isEmpty()) return
        val i = visible.indexOfFirst { it.url == selected?.url }
        val n = if (i < 0) 0 else (i + dir + visible.size) % visible.size
        selectStation(visible[n], true)
    }

    // ---------- Запись ----------

    private fun onRec() {
        val r = recorder
        if (r != null) {
            r.stop()
            Toast.makeText(this, "Останавливаю запись…", Toast.LENGTH_SHORT).show()
            return
        }
        val s = selected
        if (s == null) {
            Toast.makeText(this, "Сначала выберите станцию", Toast.LENGTH_SHORT).show()
            return
        }
        recorder = StreamRecorder(
            applicationContext, s.name, s.url, songStop,
            { sec -> updateRecLabel(sec) },
            { msg ->
                recorder = null
                recLabel.visibility = View.GONE
                updateKeys()
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        ).also { it.start() }
        updateRecLabel(0)
        updateKeys()
    }

    private fun updateRecLabel(sec: Int) {
        if (recorder == null) return
        recLabel.visibility = View.VISIBLE
        recLabel.text = String.format(Locale.US, "● REC %02d:%02d", sec / 60, sec % 60)
    }

    private fun updateKeys() {
        playBtn.background =
            if (isPlaying) darkKey(this, pc("#66BB6A"), pc("#2E7D32")) else darkKey(this)
        playBtn.setTextColor(if (isPlaying) pc("#0B2A0E") else pc("#ECEFF1"))
        recBtn.background =
            if (recorder != null) darkKey(this, pc("#FF5252"), pc("#B71C1C")) else darkKey(this, pc("#8A2A2A"), pc("#3D0D0D"))
        if (recorder == null) recBtn.setTextColor(pc("#FF5252"))
    }

    override fun onDestroy() {
        handler.removeCallbacks(meterTick)
        recorder?.stop()
        playerManager.release()
        super.onDestroy()
    }
}

// =====================================================================
//  Адаптер списка станций
// =====================================================================

class StationAdapter(
    private val items: List<Station>,
    private val onClick: (Station) -> Unit
) : RecyclerView.Adapter<StationAdapter.VH>() {

    var selected: Station? = null

    class VH(
        val row: LinearLayout,
        val led: LedView,
        val label: LinearLayout,
        val name: TextView,
        val sub: TextView
    ) : RecyclerView.ViewHolder(row)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = grad(ctx, pc("#3A2F26"), pc("#1E1712"), 8f, pc("#0F0A06"), 2f)
            setPadding(ctx.dp(8), ctx.dp(6), ctx.dp(8), ctx.dp(6))
            elevation = ctx.dp(2).toFloat()
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(ctx.dp(2), ctx.dp(4), ctx.dp(2), ctx.dp(4)) }
        }
        val led = LedView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(14), ctx.dp(30)).apply { rightMargin = ctx.dp(8) }
        }
        val label = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dp(10), ctx.dp(6), ctx.dp(10), ctx.dp(6))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val name = TextView(ctx).apply {
            textSize = 15f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(pc("#3E2723"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val sub = TextView(ctx).apply {
            textSize = 13f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setTextColor(pc("#5D4037"))
        }
        label.addView(name)
        label.addView(sub)
        row.addView(led)
        row.addView(label)
        return VH(row, led, label, name, sub)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ctx = holder.row.context
        val s = items[position]
        val active = s.url == selected?.url

        holder.name.text = s.name
        holder.sub.text = "${s.genre} · ${s.country}"

        holder.led.lit = active

        holder.label.background = when {
            active -> grad(ctx, pc("#FFD98A"), pc("#E8A23C"), 6f, pc("#6B5A3E"), 1.5f)
            s.genre.equals("Reggae", ignoreCase = true) ->
                grad(ctx, pc("#E4F0CF"), pc("#C5DCA8"), 6f, pc("#6B5A3E"), 1.5f)
            else -> grad(ctx, pc("#FBF0D9"), pc("#E6D2A6"), 6f, pc("#6B5A3E"), 1.5f)
        }

        holder.row.setOnClickListener { onClick(s) }
    }

    override fun getItemCount() = items.size
}
