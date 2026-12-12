package com.example.rapreggae

import android.animation.ValueAnimator
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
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
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// =====================================================================
//  Вспомогательные функции
// =====================================================================

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun pc(s: String): Int = Color.parseColor(s)

fun shade(color: Int, f: Float): Int = Color.argb(
    Color.alpha(color),
    (Color.red(color) * f).toInt().coerceIn(0, 255),
    (Color.green(color) * f).toInt().coerceIn(0, 255),
    (Color.blue(color) * f).toInt().coerceIn(0, 255)
)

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

// =====================================================================
//  Вибро-отклик (лёгкий «клик» ручек, тумблеров и кнопок)
//  Нужно разрешение в AndroidManifest.xml:
//  <uses-permission android:name="android.permission.VIBRATE" />
//  Без него сработает системный отклик (если он включён в телефоне).
// =====================================================================

object Haptics {
    private var vibrator: Vibrator? = null

    @Suppress("DEPRECATION")
    fun tick(view: View, ms: Long = 10, amp: Int = 80) {
        try {
            if (vibrator == null) {
                vibrator = view.context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val v = vibrator
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(ms, amp.coerceIn(1, 255)))
                } else {
                    v.vibrate(ms)
                }
                return
            }
        } catch (_: Throwable) {
        }
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

// =====================================================================
//  «Колодец»: вдавленное в панель углубление с внутренней тенью
// =====================================================================

private val wellPath = Path()

fun drawWell(
    c: Canvas, p: Paint, r: RectF, rad: Float, d: Float,
    top: Int = pc("#0B0B0C"), bottom: Int = pc("#2A2C2F")
) {
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(0f, r.top, 0f, r.bottom, top, bottom, Shader.TileMode.CLAMP)
    c.drawRoundRect(r, rad, rad, p)

    c.save()
    wellPath.reset()
    wellPath.addRoundRect(r, rad, rad, Path.Direction.CW)
    c.clipPath(wellPath)
    p.shader = LinearGradient(
        0f, r.top, 0f, r.top + 10 * d,
        0xDD000000.toInt(), 0x00000000, Shader.TileMode.CLAMP
    )
    c.drawRect(r.left, r.top, r.right, r.top + 10 * d, p)
    p.shader = LinearGradient(
        r.left, 0f, r.left + 8 * d, 0f,
        0xAA000000.toInt(), 0x00000000, Shader.TileMode.CLAMP
    )
    c.drawRect(r.left, r.top, r.left + 8 * d, r.bottom, p)
    c.restore()
    p.shader = null

    // тёмный ободок
    p.style = Paint.Style.STROKE
    p.strokeWidth = 1.2f * d
    p.color = 0xCC000000.toInt()
    val h1 = 0.6f * d
    c.drawRoundRect(RectF(r.left + h1, r.top + h1, r.right - h1, r.bottom - h1), rad, rad, p)

    // светлая кромка снизу-справа
    p.strokeWidth = 1.3f * d
    p.shader = LinearGradient(
        0f, r.top, 0f, r.bottom,
        intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0x66FFFFFF), floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    val h2 = 1.8f * d
    c.drawRoundRect(RectF(r.left + h2, r.top + h2, r.right - h2, r.bottom - h2), rad, rad, p)
    p.shader = null
}

class WellDrawable(
    ctx: Context,
    private val radiusDp: Float,
    private val top: Int = pc("#0B0B0C"),
    private val bottom: Int = pc("#2A2C2F")
) : Drawable() {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        drawWell(c, p, RectF(bounds), radiusDp * d, d, top, bottom)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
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
        val r = min(width, height) / 2f - 1.2f * d

        // углубление под шляпкой
        p.style = Paint.Style.FILL
        p.color = 0x99000000.toInt()
        c.drawCircle(cx, cy, r + 1.2f * d, p)
        p.color = 0x55FFFFFF
        c.drawCircle(cx + 0.5f * d, cy + 0.9f * d, r + 1.2f * d, p)
        p.color = 0xCC000000.toInt()
        c.drawCircle(cx, cy, r + 1f * d, p)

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

// =====================================================================
//  Надпись, выгравированная в металле
// =====================================================================

class EngravedText(ctx: Context, private val text: String, private val sizeSp: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val d = resources.displayMetrics.density
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (30 * d).toInt())
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, resources.displayMetrics)
        p.typeface = Typeface.create("serif", Typeface.BOLD)
        p.textSize = size
        p.textAlign = Paint.Align.CENTER
        p.letterSpacing = 0.25f
        val cx = width / 2f
        val y = height / 2f - (p.ascent() + p.descent()) / 2f

        p.style = Paint.Style.FILL
        p.color = 0xE6FFFFFF.toInt()            // свет на нижней кромке выреза
        c.drawText(text, cx + 1.1f * d, y + 1.2f * d, p)
        p.color = 0xCC1B1F23.toInt()            // тень на верхней кромке выреза
        c.drawText(text, cx - 0.7f * d, y - 0.8f * d, p)
        p.shader = LinearGradient(0f, y - size, 0f, y + 4 * d, pc("#262B30"), pc("#5E666E"), Shader.TileMode.CLAMP)
        c.drawText(text, cx, y, p)
        p.shader = null
    }
}

// =====================================================================
//  Объёмная клавиша: в «колодце», нажимается вниз, тень уменьшается
// =====================================================================

class KeyView(ctx: Context) : View(ctx) {
    companion object {
        const val NONE = 0
        const val PLAY = 1
        const val STOP = 2
        const val PREV = 3
        const val NEXT = 4
        const val REC = 5
    }

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    var label: String? = null
        set(v) { field = v; invalidate() }
    var icon: Int = NONE
        set(v) { field = v; invalidate() }
    var contentColor: Int = pc("#ECEFF1")
        set(v) { field = v; invalidate() }

    private var capTop = pc("#6A6D72")
    private var capBottom = pc("#2B2D30")
    private var litTop: Int? = null
    private var litBottom: Int? = null
    private var down = false

    fun setCap(top: Int, bottom: Int) {
        capTop = top
        capBottom = bottom
        invalidate()
    }

    fun setLit(top: Int?, bottom: Int?) {
        litTop = top
        litBottom = bottom
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                down = true
                invalidate()
                Haptics.tick(this, 14, 110)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val inside = e.x in 0f..width.toFloat() && e.y in 0f..height.toFloat()
                if (inside != down) {
                    down = inside
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val was = down
                down = false
                invalidate()
                if (was) performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                down = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        drawWell(c, p, RectF(0f, 0f, w, h), 10 * d, d)

        val lt = litTop
        val lb = litBottom
        val top0 = lt ?: capTop
        val bot0 = lb ?: capBottom

        val shift = if (down) 2.5f * d else 0f
        val ins = 5 * d
        val cap = RectF(ins, ins - d + shift, w - ins, h - ins - 2 * d + shift)
        val rad = 7 * d

        // свечение подсвеченной клавиши
        if (lt != null) {
            p.style = Paint.Style.FILL
            p.shader = RadialGradient(
                w / 2f, h / 2f, max(w, h) * 0.7f,
                (lt and 0x00FFFFFF) or 0x77000000, lt and 0x00FFFFFF, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null
        }

        // тень клавиши внутри колодца
        val so = if (down) 1.5f * d else 4f * d
        val layers = if (down) 2 else 4
        p.style = Paint.Style.FILL
        for (i in layers downTo 1) {
            val ex = i * 0.9f * d
            p.color = Color.argb(if (down) 40 else 34, 0, 0, 0)
            c.drawRoundRect(
                RectF(cap.left - ex, cap.top + so - ex * 0.5f, cap.right + ex, cap.bottom + so + ex),
                rad + ex, rad + ex, p
            )
        }

        // боковая грань (толщина клавиши)
        val sideOff = if (down) 0.5f * d else 3f * d
        p.color = shade(bot0, 0.55f)
        c.drawRoundRect(RectF(cap.left, cap.top + sideOff, cap.right, cap.bottom + sideOff), rad, rad, p)

        // верхняя грань
        val f = if (down) 0.82f else 1f
        p.shader = LinearGradient(0f, cap.top, 0f, cap.bottom, shade(top0, f), shade(bot0, f), Shader.TileMode.CLAMP)
        c.drawRoundRect(cap, rad, rad, p)
        p.shader = null

        // блик по краю
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * d
        p.shader = LinearGradient(
            0f, cap.top, 0f, cap.bottom,
            intArrayOf(0x99FFFFFF.toInt(), 0x00FFFFFF, 0x00000000, 0x55000000),
            floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
        val hh = 0.7f * d
        c.drawRoundRect(RectF(cap.left + hh, cap.top + hh, cap.right - hh, cap.bottom - hh), rad, rad, p)
        p.shader = null

        // значок или надпись
        val cx = cap.centerX()
        val cy = cap.centerY()
        val lab = label
        if (lab != null) {
            p.style = Paint.Style.FILL
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            p.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13f, resources.displayMetrics)
            p.textAlign = Paint.Align.CENTER
            val by = cy - (p.ascent() + p.descent()) / 2f
            p.color = 0x66000000
            c.drawText(lab, cx, by + d, p)
            p.color = contentColor
            c.drawText(lab, cx, by, p)
        } else if (icon != NONE) {
            val s = min(cap.width(), cap.height()) * 0.27f
            drawIcon(c, cx, cy + d, s, 0x77000000)
            drawIcon(c, cx, cy, s, contentColor)
        }
    }

    private fun tri(c: Canvas, x: Float, cy: Float, s: Float, right: Boolean) {
        path.reset()
        if (right) {
            path.moveTo(x - s * 0.55f, cy - s)
            path.lineTo(x + s * 0.55f, cy)
            path.lineTo(x - s * 0.55f, cy + s)
        } else {
            path.moveTo(x + s * 0.55f, cy - s)
            path.lineTo(x - s * 0.55f, cy)
            path.lineTo(x + s * 0.55f, cy + s)
        }
        path.close()
        c.drawPath(path, p)
    }

    private fun drawIcon(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        when (icon) {
            PLAY -> {
                path.reset()
                path.moveTo(cx - s * 0.7f, cy - s)
                path.lineTo(cx + s, cy)
                path.lineTo(cx - s * 0.7f, cy + s)
                path.close()
                c.drawPath(path, p)
            }
            STOP -> c.drawRoundRect(
                RectF(cx - s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.85f), 2 * d, 2 * d, p
            )
            PREV -> {
                tri(c, cx - s * 0.55f, cy, s, false)
                tri(c, cx + s * 0.55f, cy, s, false)
            }
            NEXT -> {
                tri(c, cx - s * 0.55f, cy, s, true)
                tri(c, cx + s * 0.55f, cy, s, true)
            }
            REC -> c.drawCircle(cx, cy, s * 0.95f, p)
        }
    }
}

// =====================================================================
//  Строка станции: пресет-кнопка в колодце, лампочка слева.
//  Выбранная станция «утоплена» и горит, как в старых радиолах.
// =====================================================================

class StationRowView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private var name = ""
    private var sub = ""
    private var reggae = false
    private var active = false
    private var down = false

    fun bind(name: String, sub: String, reggae: Boolean, active: Boolean) {
        this.name = name
        this.sub = sub
        this.reggae = reggae
        this.active = active
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                down = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val inside = e.x in 0f..width.toFloat() && e.y in 0f..height.toFloat()
                if (inside != down) {
                    down = inside
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val was = down
                down = false
                invalidate()
                if (was) {
                    Haptics.tick(this, 12, 90)
                    performClick()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                down = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        drawWell(c, p, RectF(2 * d, 1 * d, w - 2 * d, h - 1 * d), 9 * d, d, pc("#0A0604"), pc("#2A190D"))

        // Лампочка
        val ledCx = 20 * d
        val ledCy = h / 2f
        val lens = RectF(ledCx - 6 * d, ledCy - 13 * d, ledCx + 6 * d, ledCy + 13 * d)
        if (active) {
            p.style = Paint.Style.FILL
            p.shader = RadialGradient(
                ledCx, ledCy, 30 * d, 0x99FF8A1E.toInt(), 0x00FF8A1E, Shader.TileMode.CLAMP
            )
            c.drawCircle(ledCx, ledCy, 30 * d, p)
            p.shader = null
        }
        p.style = Paint.Style.FILL
        p.shader = if (active)
            LinearGradient(0f, lens.top, 0f, lens.bottom, intArrayOf(pc("#FFE9B0"), pc("#FF9A2E"), pc("#C85A00")), null, Shader.TileMode.CLAMP)
        else
            LinearGradient(0f, lens.top, 0f, lens.bottom, pc("#52402F"), pc("#1E140D"), Shader.TileMode.CLAMP)
        c.drawRoundRect(lens, 4 * d, 4 * d, p)
        p.shader = null
        p.color = if (active) 0xAAFFFFFF.toInt() else 0x33FFFFFF
        c.drawRoundRect(RectF(lens.left + 2 * d, lens.top + 2 * d, lens.left + 5 * d, lens.top + 11 * d), 1.5f * d, 1.5f * d, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = pc("#0A0604")
        c.drawRoundRect(lens, 4 * d, 4 * d, p)

        // Пластина
        val sunk = down || active
        val shift = if (sunk) 2.5f * d else 0f
        val cap = RectF(40 * d, 6 * d + shift, w - 10 * d, h - 10 * d + shift)
        val rad = 7 * d

        val topC: Int
        val botC: Int
        when {
            active -> { topC = pc("#FFDE98"); botC = pc("#E8A23C") }
            reggae -> { topC = pc("#E8F2D4"); botC = pc("#BCD49A") }
            else -> { topC = pc("#FBF1DB"); botC = pc("#E0CA9A") }
        }

        val so = if (sunk) 1.5f * d else 4f * d
        val layers = if (sunk) 2 else 4
        p.style = Paint.Style.FILL
        for (i in layers downTo 1) {
            val ex = i * 0.9f * d
            p.color = Color.argb(if (sunk) 40 else 34, 0, 0, 0)
            c.drawRoundRect(
                RectF(cap.left - ex, cap.top + so - ex * 0.5f, cap.right + ex, cap.bottom + so + ex),
                rad + ex, rad + ex, p
            )
        }
        val sideOff = if (sunk) 0.5f * d else 3f * d
        p.color = shade(botC, 0.5f)
        c.drawRoundRect(RectF(cap.left, cap.top + sideOff, cap.right, cap.bottom + sideOff), rad, rad, p)

        val f = if (sunk) 0.9f else 1f
        p.shader = LinearGradient(0f, cap.top, 0f, cap.bottom, shade(topC, f), shade(botC, f), Shader.TileMode.CLAMP)
        c.drawRoundRect(cap, rad, rad, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * d
        p.shader = LinearGradient(
            0f, cap.top, 0f, cap.bottom,
            intArrayOf(0xCCFFFFFF.toInt(), 0x00FFFFFF, 0x00000000, 0x55000000),
            floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
        val hh = 0.7f * d
        c.drawRoundRect(RectF(cap.left + hh, cap.top + hh, cap.right - hh, cap.bottom - hh), rad, rad, p)
        p.shader = null
        p.strokeWidth = 1f * d
        p.color = 0x66402818
        c.drawRoundRect(cap, rad, rad, p)

        // Текст
        val avail = cap.width() - 24 * d
        p.style = Paint.Style.FILL
        tp.typeface = Typeface.create("serif", Typeface.BOLD)
        tp.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15f, resources.displayMetrics)
        tp.color = pc("#3E2723")
        val n1 = TextUtils.ellipsize(name, tp, avail, TextUtils.TruncateAt.END).toString()
        c.drawText(n1, cap.left + 12 * d, cap.top + cap.height() * 0.45f, tp)

        tp.typeface = Typeface.create("serif", Typeface.NORMAL)
        tp.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics)
        tp.color = pc("#5D4037")
        val n2 = TextUtils.ellipsize(sub, tp, avail, TextUtils.TruncateAt.END).toString()
        c.drawText(n2, cap.left + 12 * d, cap.top + cap.height() * 0.80f, tp)
    }
}

// =====================================================================
//  Алюминиевый тумблер: гайка, втулка, металлический рычаг вверх / вниз
//  Верхнее положение = 0, нижнее = последнее.
// =====================================================================

class ToggleView(ctx: Context, private val n: Int = 2) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    var pos = 0
    private var lean = leanOf(0)
    private var anim: ValueAnimator? = null
    var onChange: ((Int) -> Unit)? = null

    // -1 = рычаг вверх, 0 = к зрителю (середина), +1 = вниз
    private fun leanOf(i: Int): Float = if (n <= 1) 0f else -1f + 2f * i / (n - 1)

    fun setPosSilently(v: Int) {
        pos = v.coerceIn(0, n - 1)
        anim?.cancel()
        lean = leanOf(pos)
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                if (e.x in 0f..width.toFloat() && e.y in 0f..height.toFloat()) {
                    val np = when {
                        n == 2 -> 1 - pos
                        e.y < height / 2f -> max(pos - 1, 0)
                        else -> min(pos + 1, n - 1)
                    }
                    if (np != pos) {
                        pos = np
                        anim?.cancel()
                        anim = ValueAnimator.ofFloat(lean, leanOf(pos)).apply {
                            duration = 170
                            interpolator = OvershootInterpolator(2.4f)
                            addUpdateListener { lean = it.animatedValue as Float; invalidate() }
                            start()
                        }
                        Haptics.tick(this, 18, 140)
                        onChange?.invoke(pos)
                    }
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
        val half = min(width, height) / 2f
        val rr = half * 0.62f           // радиус гайки

        // Углубление в панели
        val wr = half * 0.98f
        drawWell(c, p, RectF(cx - wr, cy - wr, cx + wr, cy + wr), wr, d, pc("#060302"), pc("#2A180B"))

        // Шестигранная гайка
        path.reset()
        for (i in 0 until 6) {
            val a = Math.toRadians(30.0 + 60.0 * i)
            val x = cx + cos(a).toFloat() * rr
            val y = cy + sin(a).toFloat() * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        p.style = Paint.Style.FILL
        p.color = 0x66000000
        c.save()
        c.translate(1.2f * d, 2f * d)
        c.drawPath(path, p)
        c.restore()
        p.shader = SweepGradient(
            cx, cy,
            intArrayOf(
                pc("#F4F6F8"), pc("#9AA1A7"), pc("#E6E9EC"), pc("#7F868C"),
                pc("#F0F2F4"), pc("#9AA1A7"), pc("#F4F6F8")
            ), null
        )
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * d
        p.color = pc("#3A4046")
        c.drawPath(path, p)

        // Шайба с резьбой и тёмное отверстие под рычагом
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx - rr * 0.3f, cy - rr * 0.3f, rr * 1.1f,
            intArrayOf(pc("#FBFCFD"), pc("#AEB4BA"), pc("#6A7177")),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, rr * 0.74f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.8f * d
        p.color = 0x55202428
        c.drawCircle(cx, cy, rr * 0.60f, p)
        c.drawCircle(cx, cy, rr * 0.50f, p)
        p.strokeWidth = d
        p.color = 0xAA2A2F34.toInt()
        c.drawCircle(cx, cy, rr * 0.74f, p)
        p.style = Paint.Style.FILL
        p.color = pc("#15181B")
        c.drawCircle(cx, cy, rr * 0.36f, p)

        // Геометрия рычага
        val tipR0 = 4.6f * d
        val len = height / 2f - tipR0 - 2f * d
        val tipY = cy + lean * len
        val absL = abs(lean)
        val tipR = tipR0 + 2.4f * d * (1f - absL)     // когда рычаг смотрит на нас, шарик крупнее
        val wb = 7.6f * d
        val wt = 4.2f * d
        val dirY = if (lean < 0f) -1f else 1f
        val sx = 2.2f * d
        val sy = 3.6f * d

        // Тень рычага на панели
        p.style = Paint.Style.FILL
        p.color = 0x66000000
        if (absL > 0.04f) {
            path.reset()
            path.moveTo(cx - wb / 2f + sx, cy + sy)
            path.lineTo(cx + wb / 2f + sx, cy + sy)
            path.lineTo(cx + wt / 2f + sx, tipY + sy)
            path.lineTo(cx - wt / 2f + sx, tipY + sy)
            path.close()
            c.drawPath(path, p)
        }
        c.drawCircle(cx + sx, tipY + sy, tipR, p)

        // Хромированная втулка вокруг основания рычага
        val bootLen = 9f * d * absL
        if (bootLen > 1f) {
            val by = cy + dirY * bootLen
            val bw0 = 12f * d
            val bw1 = 10f * d
            path.reset()
            path.moveTo(cx - bw0 / 2f, cy)
            path.lineTo(cx + bw0 / 2f, cy)
            path.lineTo(cx + bw1 / 2f, by)
            path.lineTo(cx - bw1 / 2f, by)
            path.close()
            p.shader = LinearGradient(
                cx - bw0 / 2f, 0f, cx + bw0 / 2f, 0f,
                intArrayOf(pc("#5C6368"), pc("#F7F9FA"), pc("#A8AEB3"), pc("#4C5257")),
                floatArrayOf(0f, 0.32f, 0.7f, 1f), Shader.TileMode.CLAMP
            )
            c.drawPath(path, p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.9f * d
            p.color = 0x88202428.toInt()
            for (k in 1..2) {
                val gy = cy + dirY * bootLen * k / 3f
                val gw = (bw0 - (bw0 - bw1) * k / 3f) / 2f
                c.drawLine(cx - gw, gy, cx + gw, gy, p)
            }
            p.style = Paint.Style.FILL
        }

        // Сам рычаг: конус с цилиндрической светотенью
        if (absL > 0.04f) {
            path.reset()
            path.moveTo(cx - wb / 2f, cy)
            path.lineTo(cx + wb / 2f, cy)
            path.lineTo(cx + wt / 2f, tipY)
            path.lineTo(cx - wt / 2f, tipY)
            path.close()
            p.shader = LinearGradient(
                cx - wb / 2f, 0f, cx + wb / 2f, 0f,
                intArrayOf(pc("#585E63"), pc("#FFFFFF"), pc("#B6BCC1"), pc("#4E5459")),
                floatArrayOf(0f, 0.3f, 0.68f, 1f), Shader.TileMode.CLAMP
            )
            c.drawPath(path, p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.8f * d
            p.color = 0x77000000
            c.drawPath(path, p)
            p.style = Paint.Style.FILL
        }

        // Шарнирный шарик у основания
        p.shader = RadialGradient(
            cx - 2f * d, cy - 2f * d, 8f * d,
            intArrayOf(pc("#FFFFFF"), pc("#B9BFC4"), pc("#575D62")),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, 5.6f * d, p)

        // Шарик на конце рычага
        p.shader = RadialGradient(
            cx - tipR * 0.35f, tipY - tipR * 0.35f, tipR * 1.5f,
            intArrayOf(pc("#FFFFFF"), pc("#C9CED2"), pc("#5E6469")),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, tipY, tipR, p)
        p.shader = null
        p.color = 0xCCFFFFFF.toInt()
        c.drawCircle(cx - tipR * 0.38f, tipY - tipR * 0.4f, tipR * 0.2f, p)
    }
}

// =====================================================================
//  Ручка: алюминиевая шляпка с накаткой, риски вырезаны в дереве
// =====================================================================

class KnobView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    var value = 0.5f
    var onChange: ((Float) -> Unit)? = null
    var onRelease: (() -> Unit)? = null
    private var lastY = 0f
    private var lastDetent = -1
    private val detents = 24

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setValueSilently(v: Float) {
        value = v.coerceIn(0f, 1f)
        lastDetent = (value * detents).toInt()
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                lastY = e.y
                lastDetent = (value * detents).toInt()
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = lastY - e.y
                lastY = e.y
                value = (value + dy / (130 * d)).coerceIn(0f, 1f)
                val det = (value * detents).toInt()
                if (det != lastDetent) {
                    lastDetent = det
                    Haptics.tick(this, 9, 90)
                }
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
        val rad = min(width, height) / 2f * 0.95f

        // 1. Риски, вырезанные в дереве (тёмный пропил + светлая кромка снизу)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0..10) {
            val a = Math.toRadians(135.0 + 270.0 * i / 10.0)
            val big = i % 5 == 0
            val r1 = rad * (if (big) 0.86f else 0.91f)
            val r2 = rad
            val x1 = cx + cos(a).toFloat() * r1
            val y1 = cy + sin(a).toFloat() * r1
            val x2 = cx + cos(a).toFloat() * r2
            val y2 = cy + sin(a).toFloat() * r2
            p.strokeWidth = 2f * d
            p.color = 0x99FFD9A8.toInt()
            c.drawLine(x1 + 0.9f * d, y1 + 0.9f * d, x2 + 0.9f * d, y2 + 0.9f * d, p)
            p.color = 0xF0120A04.toInt()
            c.drawLine(x1, y1, x2, y2, p)
        }

        // 2. Колодец в дереве
        val wr = rad * 0.80f
        drawWell(c, p, RectF(cx - wr, cy - wr, cx + wr, cy + wr), wr, d, pc("#060302"), pc("#2A180B"))

        val kr = rad * 0.70f

        // 3. Тень от ручки (внутри колодца)
        c.save()
        clip.reset()
        clip.addCircle(cx, cy, wr, Path.Direction.CW)
        c.clipPath(clip)
        p.style = Paint.Style.FILL
        p.maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.NORMAL)
        p.color = 0xCC000000.toInt()
        c.drawCircle(cx + 1.8f * d, cy + 3f * d, kr, p)
        p.maskFilter = null
        c.restore()

        // 4. Боковая поверхность
        p.shader = RadialGradient(
            cx - kr * 0.35f, cy - kr * 0.4f, kr * 1.6f,
            intArrayOf(pc("#D9DDE1"), pc("#8F959B"), pc("#3F4449")),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, kr, p)
        p.shader = null

        // 5. Накатка (вращается вместе с ручкой)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.BUTT
        p.strokeWidth = 1.1f * d
        val rot = value * 270.0
        for (i in 0 until 48) {
            val a = Math.toRadians(i * 7.5 + rot)
            val r1 = kr * 0.86f
            val r2 = kr * 0.995f
            val x1 = cx + cos(a).toFloat() * r1
            val y1 = cy + sin(a).toFloat() * r1
            val x2 = cx + cos(a).toFloat() * r2
            val y2 = cy + sin(a).toFloat() * r2
            p.color = 0x66000000
            c.drawLine(x1, y1, x2, y2, p)
            p.color = 0x40FFFFFF
            c.drawLine(x1 + 0.9f * d, y1, x2 + 0.9f * d, y2, p)
        }

        // 6. Верхняя алюминиевая поверхность (шлифовка по кругу)
        val tr = kr * 0.80f
        p.style = Paint.Style.FILL
        p.shader = SweepGradient(
            cx, cy,
            intArrayOf(
                pc("#F4F6F8"), pc("#A9B0B6"), pc("#E9ECEF"), pc("#8D949A"),
                pc("#F4F6F8"), pc("#A9B0B6"), pc("#E9ECEF"), pc("#8D949A"), pc("#F4F6F8")
            ), null
        )
        c.drawCircle(cx, cy, tr, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.6f * d
        for (k in 1..5) {
            p.color = if (k % 2 == 0) 0x22FFFFFF else 0x22000000
            c.drawCircle(cx, cy, tr * k / 6f, p)
        }

        // фаска верхней поверхности
        p.strokeWidth = 1.6f * d
        p.shader = LinearGradient(
            cx - tr, cy - tr, cx + tr, cy + tr,
            0xFFFFFFFF.toInt(), 0xFF3A4046.toInt(), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, tr, p)
        p.shader = null

        // 7. Указатель (прорезь)
        val a = Math.toRadians(135.0 + 270.0 * value)
        val p1 = tr * 0.22f
        val p2 = tr * 0.88f
        val ux1 = cx + cos(a).toFloat() * p1
        val uy1 = cy + sin(a).toFloat() * p1
        val ux2 = cx + cos(a).toFloat() * p2
        val uy2 = cy + sin(a).toFloat() * p2
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 2.6f * d
        p.color = 0xCCFFFFFF.toInt()
        c.drawLine(ux1 + 0.8f * d, uy1 + 0.8f * d, ux2 + 0.8f * d, uy2 + 0.8f * d, p)
        p.color = pc("#23282D")
        c.drawLine(ux1, uy1, ux2, uy2, p)

        // 8. Блик
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx - tr * 0.35f, cy - tr * 0.45f, tr * 0.75f,
            0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, tr, p)
        p.shader = null
    }
}

// =====================================================================
//  Круглый магнит-катушка внизу стрелочного прибора
// =====================================================================

fun drawHub(c: Canvas, p: Paint, cx: Float, cy: Float, r: Float, d: Float) {
    p.style = Paint.Style.FILL
    p.color = 0x66000000
    c.drawCircle(cx + 1.2f * d, cy + 2f * d, r, p)

    p.shader = SweepGradient(
        cx, cy,
        intArrayOf(pc("#F4F6F8"), pc("#8A9096"), pc("#E6E9EC"), pc("#6E757B"), pc("#F4F6F8")), null
    )
    c.drawCircle(cx, cy, r, p)
    p.shader = RadialGradient(
        cx - r * 0.2f, cy - r * 0.25f, r,
        intArrayOf(pc("#4A4E52"), pc("#101213"), pc("#050506")),
        floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r * 0.72f, p)
    p.shader = null

    p.style = Paint.Style.STROKE
    p.strokeWidth = 0.8f * d
    p.color = 0x44FFFFFF
    c.drawCircle(cx, cy, r * 0.56f, p)

    p.style = Paint.Style.FILL
    p.shader = RadialGradient(
        cx - r * 0.1f, cy - r * 0.1f, r * 0.3f,
        intArrayOf(pc("#FFFFFF"), pc("#7A8086")), null, Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r * 0.26f, p)
    p.shader = null
    p.style = Paint.Style.STROKE
    p.strokeWidth = d
    p.color = 0xFF2A2A2A.toInt()
    c.drawLine(cx - r * 0.2f, cy, cx + r * 0.2f, cy, p)

    p.strokeWidth = d
    p.color = 0xCC2A2F34.toInt()
    c.drawCircle(cx, cy, r, p)
}

// =====================================================================
//  Шкала настройки: дуга, цифры над делениями, игла из магнита
// =====================================================================

class DialView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    var pos = 0.5f
    private var anim: ValueAnimator? = null
    private var wobbleAnim: ValueAnimator? = null
    private var playing = false
    private var wob = 0f

    fun setFrequency(f: Float) {
        val target = ((f - 88f) / 20f).coerceIn(0f, 1f)
        anim?.cancel()
        anim = ValueAnimator.ofFloat(pos, target).apply {
            duration = 450
            addUpdateListener { pos = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    /** Пока играет радио, магнит чуть «колыхает» стрелку. */
    fun setPlaying(b: Boolean) {
        playing = b
        if (b) {
            startWobble()
        } else {
            wobbleAnim?.cancel()
            wob = 0f
            invalidate()
        }
    }

    private fun startWobble() {
        wobbleAnim?.cancel()
        wobbleAnim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
            duration = 1700
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val a = it.animatedValue as Float
                wob = 0.9f * sin(a * 3f) + 0.5f * sin(a * 7f + 1f)
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (playing) startWobble()
    }

    override fun onDetachedFromWindow() {
        wobbleAnim?.cancel()
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val r = RectF(0f, 0f, w, h)
        val cr = 8 * d

        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            w / 2f, h * 0.95f, max(w, h) * 0.95f,
            intArrayOf(pc("#FFF3C8"), pc("#F2D88F"), pc("#B98A3E")),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(r, cr, cr, p)
        p.shader = null

        c.save()
        clip.reset()
        clip.addRoundRect(r, cr, cr, Path.Direction.CW)
        c.clipPath(clip)

        // Центр магнита на нижнем крае шкалы
        val px = w / 2f
        val py = h + 1f * d
        val maxR = (w / 2f - 14 * d) / sin(Math.toRadians(50.0)).toFloat() - 12 * d
        val rr = min(maxR, py - 34 * d)
        val arc = RectF(px - rr, py - rr, px + rr, py + rr)

        // Дуга с делениями (деления смотрят вниз к магниту)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = pc("#3E2A14")
        c.drawArc(arc, -140f, 100f, false, p)

        p.typeface = Typeface.create("serif", Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        for (i in 0..40) {
            val ang = Math.toRadians(-90.0 - 50.0 + 100.0 * i / 40.0)
            val big = i % 10 == 0
            val len = (if (big) 11 else if (i % 5 == 0) 8 else 5) * d
            val x1 = px + cos(ang).toFloat() * rr
            val y1 = py + sin(ang).toFloat() * rr
            val x2 = px + cos(ang).toFloat() * (rr - len)
            val y2 = py + sin(ang).toFloat() * (rr - len)
            p.style = Paint.Style.STROKE
            p.strokeWidth = if (big) 2f * d else 1f * d
            p.color = pc("#3E2A14")
            c.drawLine(x1, y1, x2, y2, p)
            if (big) {
                // цифры выше линии с делениями
                val tx = px + cos(ang).toFloat() * (rr + 10 * d)
                val ty = py + sin(ang).toFloat() * (rr + 10 * d)
                p.style = Paint.Style.FILL
                p.textSize = 10.5f * d
                c.drawText((88 + i / 2).toString(), tx, ty + 3.5f * d, p)
            }
        }
        p.style = Paint.Style.FILL
        p.textSize = 8.5f * d
        p.textAlign = Paint.Align.RIGHT
        c.drawText("MHz", w - 9 * d, 15 * d, p)
        p.textAlign = Paint.Align.LEFT
        c.drawText("FM", 9 * d, 15 * d, p)

        // Стрелка (с лёгким колебанием)
        val ang = Math.toRadians(-90.0 - 50.0 + 100.0 * pos + wob)
        val ex = px + cos(ang).toFloat() * (rr + 4 * d)
        val ey = py + sin(ang).toFloat() * (rr + 4 * d)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 2.6f * d
        p.color = 0x55000000
        c.drawLine(px + 2 * d, py + 2.5f * d, ex + 2 * d, ey + 2.5f * d, p)
        p.strokeWidth = 2.2f * d
        p.color = pc("#D32F2F")
        c.drawLine(px, py, ex, ey, p)

        // Магнит в основании стрелки
        drawHub(c, p, px, py, 12 * d, d)

        // Блик стекла
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, w * 0.6f, h * 0.9f, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        clip.reset()
        clip.moveTo(0f, 0f)
        clip.lineTo(w * 0.62f, 0f)
        clip.lineTo(w * 0.18f, h)
        clip.lineTo(0f, h)
        clip.close()
        c.drawPath(clip, p)
        p.shader = null

        // Внутренняя тень по краям (стекло утоплено)
        p.shader = LinearGradient(0f, 0f, 0f, 12 * d, 0x88000000.toInt(), 0x00000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, 12 * d, p)
        p.shader = LinearGradient(0f, 0f, 9 * d, 0f, 0x66000000, 0x00000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 9 * d, h, p)
        p.shader = LinearGradient(w, 0f, w - 9 * d, 0f, 0x44000000, 0x00000000, Shader.TileMode.CLAMP)
        c.drawRect(w - 9 * d, 0f, w, h, p)
        p.shader = null
        c.restore()

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = 0xCC1A0E06.toInt()
        c.drawRoundRect(RectF(0.7f * d, 0.7f * d, w - 0.7f * d, h - 0.7f * d), cr, cr, p)
    }
}

// =====================================================================
//  «Ламповое» табло: стеклянные колбы с оранжевой жидкостью.
//  Пока играет радио, жидкость колышется, как вода. За колбами видны
//  задние лампы.
// =====================================================================

class NixieView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpPath = Path()
    private val wave = Path()
    private val surf = Path()
    private val tfGhost = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val tfLit = Typeface.create("sans-serif", Typeface.BOLD)
    private val weights = floatArrayOf(1f, 1f, 1f, 0.5f, 1f)
    private val tubes = ArrayList<RectF>()
    private val lits = BooleanArray(5)

    private var text: String = "     "
    private var playing = false
    private var energy = 0f
    private var energyTarget = 0f
    private var dirty = true
    private var bmpUnder: Bitmap? = null
    private var bmpOver: Bitmap? = null

    private val liquidColors = intArrayOf(pc("#EEF08A22"), pc("#EEC4520E"), pc("#EE5E2204"))

    private val ticker = object : Runnable {
        override fun run() {
            invalidate()
            if (playing) postOnAnimation(this)
        }
    }

    fun setValue(s: String) {
        text = s.padStart(5, ' ').takeLast(5)
        dirty = true
        invalidate()
    }

    fun setPlaying(b: Boolean) {
        if (b == playing) return
        playing = b
        if (b) postOnAnimation(ticker) else invalidate()
    }

    /** Сила «звука» 0..1: чем больше, тем выше волны в колбах. */
    fun setEnergy(e: Float) {
        energyTarget = e.coerceIn(0f, 1f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (playing) postOnAnimation(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        tubes.clear()
        val padX = 6 * d
        val top = 9 * d
        val bottom = h - 6 * d
        val right = w - 9 * d
        val gap = 7 * d
        val unit = (right - padX - gap * 4) / weights.sum()
        var x = padX
        for (i in 0 until 5) {
            val tw = unit * weights[i]
            tubes.add(RectF(x, top, x + tw, bottom))
            x += tw + gap
        }
        dirty = true
    }

    private fun tubePath(r: RectF, rr: Float) {
        tmpPath.reset()
        tmpPath.addRoundRect(
            r, floatArrayOf(rr, rr, rr, rr, 4 * d, 4 * d, 4 * d, 4 * d), Path.Direction.CW
        )
    }

    private fun radiusOf(r: RectF) = min(r.width() * 0.45f, 14 * d)

    // ---------- Статичные слои (рисуются один раз при смене текста) ----------

    private fun rebuild() {
        dirty = false
        val w = width
        val h = height
        if (w <= 0 || h <= 0 || tubes.size < 5) return
        bmpUnder?.recycle()
        bmpOver?.recycle()
        val a = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmpUnder = a
        bmpOver = b
        val ca = Canvas(a)
        val cb = Canvas(b)

        for (i in 0 until 5) {
            val ch = text[i]
            lits[i] = if (i == 3) ch == '.' else (ch.isDigit() || ch == '-')
        }
        for (i in 0 until 5) drawBack(ca, tubes[i], lits[i])
        for (i in 0 until 5) if (lits[i]) drawBloom(ca, tubes[i])
        for (i in 0 until 5) drawUnder(ca, tubes[i], lits[i])
        for (i in 0 until 5) drawOver(cb, tubes[i], text[i], i == 3, lits[i])
    }

    /** Задняя лампа, чуть выше и правее передней. */
    private fun drawBack(c: Canvas, r: RectF, lit: Boolean) {
        val br = RectF(r.left + 3 * d, r.top - 3 * d, r.right + 3 * d, r.bottom - 3 * d)
        val rr = radiusOf(br)
        tubePath(br, rr)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, br.top, 0f, br.bottom, pc("#2B2118"), pc("#0A0604"), Shader.TileMode.CLAMP)
        c.drawPath(tmpPath, p)
        p.shader = null

        c.save()
        c.clipPath(tmpPath)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.8f * d
        p.color = if (lit) 0x66FF9A40 else 0x33B08050
        var wx = br.left + br.width() * 0.25f
        for (k in 0 until 3) {
            c.drawLine(wx, br.top + 4 * d, wx, br.bottom - 4 * d, p)
            wx += br.width() * 0.25f
        }
        if (lit) {
            p.style = Paint.Style.FILL
            p.shader = RadialGradient(
                br.centerX(), br.centerY(), br.height() * 0.6f,
                0x44FF7A1A, 0x00FF7A1A, Shader.TileMode.CLAMP
            )
            c.drawRect(br, p)
            p.shader = null
        }
        c.restore()

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        p.color = 0x99594632.toInt()
        c.drawPath(tmpPath, p)
    }

    private fun drawBloom(c: Canvas, r: RectF) {
        val rr = radiusOf(r)
        p.style = Paint.Style.FILL
        p.maskFilter = BlurMaskFilter(10 * d, BlurMaskFilter.Blur.NORMAL)
        p.color = 0x66FF6A00
        c.drawRoundRect(RectF(r.left - 2 * d, r.top - 1 * d, r.right + 2 * d, r.bottom + 2 * d), rr, rr, p)
        p.maskFilter = null
    }

    /** Тёмное стекло колбы (под жидкостью). */
    private fun drawUnder(c: Canvas, r: RectF, lit: Boolean) {
        val rr = radiusOf(r)
        tubePath(r, rr)
        p.style = Paint.Style.FILL
        p.shader = if (lit)
            RadialGradient(
                r.centerX(), r.centerY(), max(r.width(), r.height()) * 0.8f,
                intArrayOf(pc("#3A1A08"), pc("#1A0B05"), pc("#0C0604")),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
        else
            LinearGradient(
                r.left, 0f, r.right, 0f,
                intArrayOf(pc("#33291F"), pc("#0C0806"), pc("#1D1610")), null, Shader.TileMode.CLAMP
            )
        c.drawPath(tmpPath, p)
        p.shader = null
    }

    /** Слой поверх жидкости: сетка, цифры, свечение, блики стекла. */
    private fun drawOver(c: Canvas, r: RectF, ch: Char, isDot: Boolean, lit: Boolean) {
        val rr = radiusOf(r)
        val cx = r.centerX()
        val cy = r.centerY()

        tubePath(r, rr)
        c.save()
        c.clipPath(tmpPath)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.7f * d
        p.color = if (lit) 0x33FFC070 else 0x22FFB066
        var gx = r.left
        while (gx < r.right) {
            c.drawLine(gx, r.top, gx, r.bottom, p)
            gx += 5 * d
        }
        var gy = r.top
        while (gy < r.bottom) {
            c.drawLine(r.left, gy, r.right, gy, p)
            gy += 5 * d
        }
        c.restore()

        val fs = min(r.height() * 0.58f, r.width() * 1.7f)

        if (!isDot) {
            p.style = Paint.Style.FILL
            p.typeface = tfGhost
            p.textSize = fs
            p.textAlign = Paint.Align.CENTER
            p.color = if (lit) 0x33200A02 else 0x55552A10
            c.drawText("8", cx, cy - (p.ascent() + p.descent()) / 2f, p)
        }

        if (lit) {
            if (isDot) {
                val dy = r.bottom - r.height() * 0.22f
                p.style = Paint.Style.FILL
                p.maskFilter = BlurMaskFilter(9 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#FF5A00")
                c.drawCircle(cx, dy, r.width() * 0.45f, p)
                p.maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#FF9A2E")
                c.drawCircle(cx, dy, r.width() * 0.32f, p)
                p.maskFilter = null
                p.color = pc("#FFE9B8")
                c.drawCircle(cx, dy, r.width() * 0.2f, p)
            } else {
                p.style = Paint.Style.FILL
                p.typeface = tfLit
                p.textSize = fs
                p.textAlign = Paint.Align.CENTER
                val by = cy - (p.ascent() + p.descent()) / 2f
                val s = ch.toString()
                p.maskFilter = BlurMaskFilter(14 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#FF5A00")
                c.drawText(s, cx, by, p)
                p.maskFilter = BlurMaskFilter(5 * d, BlurMaskFilter.Blur.NORMAL)
                p.color = pc("#FF9A2E")
                c.drawText(s, cx, by, p)
                p.maskFilter = null
                p.color = pc("#FFE9B8")
                c.drawText(s, cx, by, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 0.8f * d
                p.color = pc("#FFF6DC")
                c.drawText(s, cx, by, p)
            }
        }

        // Контур стекла и блики
        tubePath(r, rr)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = 0xCC8A7258.toInt()
        c.drawPath(tmpPath, p)

        p.style = Paint.Style.FILL
        p.color = 0x55FFFFFF
        c.drawRoundRect(
            RectF(r.left + 3 * d, r.top + rr * 0.6f, r.left + 5.5f * d, r.bottom - 8 * d),
            2 * d, 2 * d, p
        )
        if (r.width() > 14 * d) {
            p.color = 0x22FFFFFF
            c.drawRoundRect(
                RectF(r.left + 6 * d, r.top + 3 * d, r.right - 6 * d, r.top + rr * 0.9f),
                rr * 0.5f, rr * 0.5f, p
            )
        }
    }

    // ---------- Кадр: статичный слой + колышущаяся жидкость ----------

    override fun onDraw(c: Canvas) {
        if (dirty || bmpUnder == null) rebuild()
        bmpUnder?.let { c.drawBitmap(it, 0f, 0f, null) }

        energy += (energyTarget - energy) * 0.18f
        val t = SystemClock.uptimeMillis() / 1000f
        if (tubes.size >= 5) {
            for (i in 0 until 5) drawLiquid(c, tubes[i], i, t)
        }

        bmpOver?.let { c.drawBitmap(it, 0f, 0f, null) }
    }

    private fun drawLiquid(c: Canvas, r: RectF, i: Int, t: Float) {
        val lit = lits[i]
        val rr = radiusOf(r)
        val inner = RectF(r.left + 1.5f * d, r.top + 1.5f * d, r.right - 1.5f * d, r.bottom - 1.5f * d)
        tubePath(inner, rr)
        c.save()
        c.clipPath(tmpPath)

        val frac = if (lit) 0.66f else 0.20f
        val lvl = frac + (if (playing) 0.07f * energy else 0f)
        val baseY = inner.bottom - inner.height() * lvl
        val amp = if (playing) (1.6f + 3.2f * energy) * d else 0.7f * d
        val speed = if (playing) 5f else 1.2f

        wave.reset()
        surf.reset()
        wave.moveTo(inner.left - 3 * d, inner.bottom + 2 * d)
        var x = inner.left - 3 * d
        val step = 2.5f * d
        var first = true
        while (x <= inner.right + 3 * d + step) {
            val u = x / d
            val y = baseY + amp * sin(u * 0.22f + t * speed + i * 1.7f) +
                amp * 0.45f * sin(u * 0.47f - t * speed * 1.3f)
            wave.lineTo(x, y)
            if (first) {
                surf.moveTo(x, y)
                first = false
            } else {
                surf.lineTo(x, y)
            }
            x += step
        }
        wave.lineTo(inner.right + 3 * d + step, inner.bottom + 2 * d)
        wave.close()

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, baseY - amp, 0f, inner.bottom, liquidColors,
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )
        c.drawPath(wave, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.4f * d
        p.strokeCap = Paint.Cap.ROUND
        p.color = 0xFFFFC866.toInt()
        c.drawPath(surf, p)

        // Пузырьки
        if (playing && lit) {
            p.style = Paint.Style.FILL
            p.color = 0x99FFD9A0.toInt()
            for (j in 0..1) {
                val prog = (t * (0.45f + 0.2f * j) + i * 0.31f + j * 0.5f) % 1f
                val by = inner.bottom - prog * (inner.bottom - baseY)
                val bx = inner.centerX() + (if (j == 0) -1f else 1f) * inner.width() * 0.18f * sin(t * 2f + i + j)
                c.drawCircle(bx, by, (1.1f + 0.8f * j) * d, p)
            }
        }
        c.restore()
    }
}

// =====================================================================
//  Маленький стрелочный индикатор в шапке (с магнитом внизу)
// =====================================================================

class MeterView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    var level = 0.1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val r = RectF(1 * d, 1 * d, w - 1 * d, h - 1 * d)

        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            w / 2f, h * 0.9f, max(w, h),
            intArrayOf(pc("#FFF3C8"), pc("#F2D88F"), pc("#B98A3E")),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(r, 8 * d, 8 * d, p)
        p.shader = null

        c.save()
        clip.reset()
        clip.addRoundRect(r, 8 * d, 8 * d, Path.Direction.CW)
        c.clipPath(clip)

        val px = w / 2f
        val py = h + 1f * d
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        p.color = pc("#3E2A14")
        for (i in 0..10) {
            val a = Math.toRadians(-140.0 + 100.0 * i / 10.0)
            val r1 = h * (if (i % 5 == 0) 0.58f else 0.64f)
            val r2 = h * 0.76f
            c.drawLine(
                px + cos(a).toFloat() * r1, py + sin(a).toFloat() * r1,
                px + cos(a).toFloat() * r2, py + sin(a).toFloat() * r2, p
            )
        }
        p.style = Paint.Style.FILL
        p.textSize = 7.5f * d
        p.textAlign = Paint.Align.LEFT
        c.drawText("SIGNAL", 8 * d, h - 5 * d, p)
        p.textAlign = Paint.Align.RIGHT
        c.drawText("TUNING", w - 8 * d, h - 5 * d, p)

        val a = Math.toRadians(-140.0 + 100.0 * level)
        val nl = h * 0.8f
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 2f * d
        p.color = 0x44000000
        c.drawLine(px + d, py + 1.5f * d, px + cos(a).toFloat() * nl + d, py + sin(a).toFloat() * nl + 1.5f * d, p)
        p.color = pc("#D32F2F")
        c.drawLine(px, py, px + cos(a).toFloat() * nl, py + sin(a).toFloat() * nl, p)

        // Магнит внизу
        drawHub(c, p, px, py, 9 * d, d)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(4 * d, 4 * d, w - 4 * d, h * 0.45f), 5 * d, 5 * d, p)
        p.shader = LinearGradient(0f, 0f, 0f, 10 * d, 0x77000000, 0x00000000, Shader.TileMode.CLAMP)
        c.drawRect(2 * d, 2 * d, w - 2 * d, 10 * d, p)
        p.shader = null
        c.restore()

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = 0xCC1A0E06.toInt()
        c.drawRoundRect(r, 8 * d, 8 * d, p)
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
    @Volatile var stopOnSongChange: Boolean,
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

    private lateinit var prevBtn: KeyView
    private lateinit var playBtn: KeyView
    private lateinit var stopBtn: KeyView
    private lateinit var nextBtn: KeyView
    private lateinit var recBtn: KeyView

    private val filterNames = listOf("ALL", "RAP", "REGGAE")
    private val filterKeys = mutableListOf<KeyView>()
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
            val e = if (isPlaying) 0.3f + Random.nextFloat() * 0.6f else 0f
            headerMeter.level = if (isPlaying) e else 0.05f
            nixie.setEnergy(e)
            blink = !blink
            if (recorder != null) {
                recBtn.contentColor = if (blink) pc("#FFFFFF") else pc("#FF5252")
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

    private fun makeKey(icon: Int = KeyView.NONE, label: String? = null) = KeyView(this).apply {
        this.icon = icon
        this.label = label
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
            val sp = FrameLayout.LayoutParams(dp(12), dp(12), g)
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
        f.addView(inner, FrameLayout.LayoutParams(MATCH, MATCH))
        return f
    }

    /** Углубление в панели (внутренняя тень), в которое «вставлен» элемент. */
    private fun recess(inner: View, padDp: Int, radiusDp: Float, fill: Boolean, brown: Boolean = false): FrameLayout {
        val f = FrameLayout(this)
        f.background = if (brown)
            WellDrawable(this, radiusDp, pc("#080403"), pc("#2B1A0F"))
        else
            WellDrawable(this, radiusDp)
        f.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        f.addView(inner, FrameLayout.LayoutParams(MATCH, if (fill) MATCH else WRAP))
        return f
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.wood_bg)
            setPadding(dp(12), dp(14), dp(12), dp(12))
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
        headerContent.addView(recess(bezel(headerMeter), 3, 14f, true), lp(dp(112), dp(76)))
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

        tunerTop.addView(recess(bezel(dial), 3, 14f, true), lp(0, dp(118), 1.3f))
        tunerTop.addView(recess(bezel(nixieBox), 3, 14f, true), lp(0, dp(118), 1.2f, l = dp(8)))
        tunerContent.addView(tunerTop, lp(MATCH, WRAP))

        val bandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (name in filterNames) {
            val key = makeKey(label = name)
            key.setOnClickListener { setFilter(name) }
            filterKeys.add(key)
            bandRow.addView(key, lp(0, dp(46), 1f, l = dp(3), r = dp(3)))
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
            overScrollMode = View.OVER_SCROLL_NEVER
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
        side.addView(volumeKnob, lp(dp(56), dp(56), t = dp(2)))
        side.addView(smallLabel("TUNING"), lp(WRAP, WRAP, t = dp(6)))
        side.addView(tuningKnob, lp(dp(56), dp(56), t = dp(2)))

        val togRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val col1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col1.addView(filterToggle, lp(dp(46), dp(58)))
        col1.addView(smallLabel("BAND", 8f))
        val col2 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col2.addView(songStopToggle, lp(dp(46), dp(58)))
        col2.addView(smallLabel("AUTO", 8f))
        togRow.addView(col1, lp(dp(46), WRAP))
        togRow.addView(col2, lp(dp(46), WRAP))
        side.addView(togRow, lp(WRAP, WRAP, t = dp(6)))

        middleContent.addView(recess(recycler, 5, 12f, true, brown = true), lp(0, MATCH, 1f))
        middleContent.addView(side, lp(dp(96), MATCH, l = dp(4)))
        root.addView(panel(middleContent, walnut(this, 12f), fill = true), lp(MATCH, 0, 1f, t = dp(10)))

        // ---------- Нижняя алюминиевая планка ----------
        val controlsContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val keysRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prevBtn = makeKey(KeyView.PREV)
        playBtn = makeKey(KeyView.PLAY)
        stopBtn = makeKey(KeyView.STOP)
        nextBtn = makeKey(KeyView.NEXT)
        recBtn = makeKey(KeyView.REC)
        recBtn.setCap(pc("#8A2A2A"), pc("#3D0D0D"))
        recBtn.contentColor = pc("#FF5252")
        prevBtn.setOnClickListener { step(-1) }
        playBtn.setOnClickListener { onPlayClick() }
        stopBtn.setOnClickListener { onStopClick() }
        nextBtn.setOnClickListener { step(1) }
        recBtn.setOnClickListener { onRecClick() }
        keysRow.addView(prevBtn, lp(0, dp(52), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(playBtn, lp(0, dp(52), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(stopBtn, lp(0, dp(52), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(nextBtn, lp(0, dp(52), 1f, l = dp(3), r = dp(3)))
        keysRow.addView(recBtn, lp(0, dp(52), 1f, l = dp(14), r = dp(3)))
        controlsContent.addView(keysRow, lp(MATCH, WRAP))
        controlsContent.addView(EngravedText(this, "By TBBG", 15f), lp(MATCH, WRAP, t = dp(2)))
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
        songStopToggle.setPosSilently(0)   // вверх = автостоп записи ВКЛ
        songStopToggle.onChange = { pos ->
            songStop = pos == 0
            recorder?.stopOnSongChange = songStop
            Toast.makeText(
                this,
                if (songStop) "Автостоп записи на смене песни: ВКЛ" else "Автостоп записи: ВЫКЛ (пишет, пока не нажмёте ●)",
                Toast.LENGTH_SHORT
            ).show()
        }

        setContentView(root)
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
        allStations.add(Station("SKYROCK (FRANCE)", "https://icecast.skyrock.net/s/natio_mp3_128k", "France", "Rap"))
        allStations.add(Station("HOT 97 (USA)", "https://playerservices.streamtheworld.com/api/livestream-redirect/WQHTFM.mp3", "USA", "Rap"))
        allStations.add(Station("RAP US (GERMANY)", "https://ilm.stream35.radiohost.de/ilm_iloveusonlyrapradio_mp3-192", "Germany", "Rap"))
        allStations.add(Station("PLANET HIPHOP (USA)", "http://listen.mrg.fm:8100/stream", "USA", "Rap"))

        allStations.add(Station("FIP REGGAE (FRANCE)", "http://icecast.radiofrance.fr/fipreggae-midfi.mp3", "France", "Reggae"))
        allStations.add(Station("ZIP FM (JAMAICA)", "https://stream.zeno.fm/c0ytcn43vxquv", "Jamaica", "Reggae"))
        allStations.add(Station("IRIE FM (JAMAICA)", "https://usa19.fastcast4u.com:7430/;", "Jamaica", "Reggae"))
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
            filterKeys[i].setLit(if (on) pc("#FFC95E") else null, if (on) pc("#E8A23C") else null)
            filterKeys[i].contentColor = if (on) pc("#2B1B0C") else pc("#ECEFF1")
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

    private fun onPlayClick() {
        val s = selected
        if (s == null) {
            if (visible.isNotEmpty()) selectStation(visible[0], true)
            return
        }
        if (!isPlaying) startPlay(s)
    }

    private fun onStopClick() {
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

    private fun onRecClick() {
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
        nixie.setPlaying(isPlaying)
        dial.setPlaying(isPlaying)
        playBtn.setLit(if (isPlaying) pc("#66BB6A") else null, if (isPlaying) pc("#2E7D32") else null)
        playBtn.contentColor = if (isPlaying) pc("#0B2A0E") else pc("#ECEFF1")
        val rec = recorder != null
        recBtn.setLit(if (rec) pc("#FF5252") else null, if (rec) pc("#B71C1C") else null)
        if (!rec) recBtn.contentColor = pc("#FF5252")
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

    class VH(val v: StationRowView) : RecyclerView.ViewHolder(v)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val v = StationRowView(ctx)
        v.layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(66))
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = items[position]
        val active = s.url == selected?.url
        holder.v.bind(
            s.name, "${s.genre} · ${s.country}",
            s.genre.equals("Reggae", ignoreCase = true), active
        )
        holder.v.setOnClickListener { onClick(s) }
    }

    override fun getItemCount() = items.size
}
