package com.example.rapreggae

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ---------- Вспомогательные функции ----------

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

fun metalPanel(ctx: Context) = grad(ctx, pc("#DCD2BB"), pc("#9C917A"), 14f, pc("#4E4130"), 2f)

fun keyBg(ctx: Context, active: Boolean): StateListDrawable {
    val pressed = grad(ctx, pc("#8E8268"), pc("#B7AC93"), 8f, pc("#3A2E1E"), 1.5f)
    val normal = if (active)
        grad(ctx, pc("#FFC95E"), pc("#E8A23C"), 8f, pc("#3A2E1E"), 1.5f)
    else
        grad(ctx, pc("#EFE7D2"), pc("#B7AC93"), 8f, pc("#3A2E1E"), 1.5f)
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }
}

// ---------- Шкала настройки (циферблат со стрелкой) ----------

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
        val r = RectF(2 * d, 2 * d, w - 2 * d, h - 2 * d)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, pc("#F6E2AC"), pc("#D8B068"), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, 10 * d, 10 * d, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3 * d
        p.color = pc("#5A4630")
        c.drawRoundRect(r, 10 * d, 10 * d, p)

        val left = 18 * d
        val right = w - 18 * d
        val baseY = h * 0.66f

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

        // Стрелка
        val nx = left + (right - left) * pos
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f * d
        p.color = pc("#D32F2F")
        c.drawLine(nx, h * 0.12f, nx, h * 0.9f, p)
        p.style = Paint.Style.FILL
        c.drawCircle(nx, h * 0.9f, 4 * d, p)
    }
}

// ---------- Маленький стрелочный индикатор ----------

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
        p.shader = LinearGradient(0f, 0f, 0f, h, pc("#F6E2AC"), pc("#D8B068"), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, 8 * d, 8 * d, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3 * d
        p.color = pc("#2B1B0C")
        c.drawRoundRect(r, 8 * d, 8 * d, p)

        val px = w / 2f
        val py = h * 0.92f
        p.strokeWidth = 1.2f * d
        p.color = pc("#3E2A14")
        for (i in 0..10) {
            val a = Math.toRadians((-140 + 100 * i / 10.0))
            val r1 = h * 0.60f
            val r2 = h * 0.72f
            c.drawLine(
                px + cos(a).toFloat() * r1, py + sin(a).toFloat() * r1,
                px + cos(a).toFloat() * r2, py + sin(a).toFloat() * r2, p
            )
        }
        p.style = Paint.Style.FILL
        p.textSize = 9 * d
        p.textAlign = Paint.Align.CENTER
        c.drawText("SIGNAL / TUNING", px, h * 0.50f, p)

        val a = Math.toRadians((-140 + 100 * level).toDouble())
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * d
        p.color = pc("#D32F2F")
        c.drawLine(px, py, px + cos(a).toFloat() * h * 0.78f, py + sin(a).toFloat() * h * 0.78f, p)
    }
}

// ---------- Ручка (громкость / настройка) ----------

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
                value = (value + dy / (130 * d)).coerceIn(0f, 1f)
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

        // Риски вокруг ручки
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = pc("#E6C280")
        for (i in 0..10) {
            val a = Math.toRadians(135.0 + 270.0 * i / 10.0)
            val r1 = rad * 0.88f
            val r2 = rad * 1.0f
            c.drawLine(
                cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1,
                cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2, p
            )
        }

        // Тёмное основание
        p.style = Paint.Style.FILL
        p.color = pc("#1E1208")
        c.drawCircle(cx, cy, rad * 0.82f, p)

        // Латунная шляпка
        p.shader = RadialGradient(
            cx - rad * 0.2f, cy - rad * 0.25f, rad * 0.8f,
            intArrayOf(pc("#F7ECCB"), pc("#B59A62"), pc("#5A4524")),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, rad * 0.7f, p)
        p.shader = null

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

// ---------- Главный экран ----------

class MainActivity : Activity() {

    private lateinit var playerManager: PlayerManager
    private val allStations = mutableListOf<Station>()
    private val visible = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var nixie: TextView
    private lateinit var stationName: TextView
    private lateinit var playPauseBtn: TextView
    private lateinit var dial: DialView
    private lateinit var headerMeter: MeterView
    private lateinit var tuningKnob: KnobView
    private lateinit var volumeKnob: KnobView
    private lateinit var audio: AudioManager

    private val filterNames = listOf("ALL", "RAP", "REGGAE")
    private val filterKeys = mutableListOf<TextView>()
    private var filter = "ALL"

    private var selected: Station? = null
    private var playingUrl: String? = null
    private var isPlaying = false

    private val handler = Handler(Looper.getMainLooper())
    private val meterTick = object : Runnable {
        override fun run() {
            headerMeter.level = if (isPlaying) 0.3f + Random.nextFloat() * 0.6f else 0.05f
            handler.postDelayed(this, 140)
        }
    }

    private fun lp(
        w: Int, h: Int, weight: Float = 0f,
        l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
    ) = LinearLayout.LayoutParams(w, h, weight).apply { setMargins(l, t, r, b) }

    private fun smallLabel(text: String) = TextView(this).apply {
        this.text = text
        textSize = 11f
        typeface = Typeface.create("serif", Typeface.BOLD)
        setTextColor(pc("#E6C280"))
        gravity = Gravity.CENTER
    }

    private fun makeKey(text: String, active: Boolean = false, size: Float = 14f) = TextView(this).apply {
        this.text = text
        textSize = size
        typeface = Typeface.create("serif", Typeface.BOLD)
        setTextColor(pc("#2B1B0C"))
        gravity = Gravity.CENTER
        background = keyBg(this@MainActivity, active)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // 1. Корень: дерево
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.wood_bg)
            setPadding(dp(12), dp(28), dp(12), dp(12))
        }

        // 2. Шапка: табличка с названием + индикатор
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = grad(this@MainActivity, pc("#9A6A3E"), pc("#6E4624"), 10f, pc("#3A2312"), 2f)
            setPadding(dp(14), dp(8), dp(10), dp(8))
        }
        val title = TextView(this).apply {
            text = "RAP & REGGAE\nRADIO"
            textSize = 22f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(pc("#F3DDA6"))
            setShadowLayer(3f, 2f, 2f, pc("#3A2312"))
            gravity = Gravity.CENTER
        }
        headerMeter = MeterView(this)
        header.addView(title, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(headerMeter, lp(dp(96), dp(58)))
        root.addView(header, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 3. Панель тюнера: шкала + «ламповое» табло + клавиши диапазона
        val tuner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = metalPanel(this@MainActivity)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        val tunerTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        dial = DialView(this)

        val nixieBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = grad(this@MainActivity, pc("#2A1E14"), pc("#120C07"), 8f, pc("#6B5A3E"), 2f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val displayLabel = smallLabel("STATION DISPLAY").apply { textSize = 9f }
        nixie = TextView(this).apply {
            text = "--.-"
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(pc("#FF9A2E"))
            setShadowLayer(16f, 0f, 0f, pc("#FF6A00"))
            gravity = Gravity.CENTER
        }
        stationName = TextView(this).apply {
            text = "STANDBY"
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTextColor(pc("#E6C280"))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        nixieBox.addView(displayLabel)
        nixieBox.addView(nixie)
        nixieBox.addView(stationName, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        tunerTop.addView(dial, lp(0, dp(100), 1.5f))
        tunerTop.addView(nixieBox, lp(0, dp(100), 1f, l = dp(8)))
        tuner.addView(tunerTop, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val bandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (name in filterNames) {
            val key = makeKey(name, name == filter, 13f)
            key.setOnClickListener { setFilter(name) }
            filterKeys.add(key)
            bandRow.addView(key, lp(0, dp(38), 1f, l = dp(3), r = dp(3)))
        }
        tuner.addView(bandRow, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, t = dp(10)))
        root.addView(tuner, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, t = dp(10)))

        // 4. Деревянная панель: список станций + ручки
        val middle = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = grad(this@MainActivity, pc("#7A4A28"), pc("#4A2A14"), 12f, pc("#2B180B"), 2f)
            setPadding(dp(8), dp(8), dp(8), dp(8))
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
        side.addView(smallLabel("VOLUME"))
        side.addView(volumeKnob, lp(dp(78), dp(78), t = dp(4)))
        side.addView(smallLabel("TUNING"), lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, t = dp(28)))
        side.addView(tuningKnob, lp(dp(78), dp(78), t = dp(4)))

        middle.addView(recycler, lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        middle.addView(side, lp(dp(92), ViewGroup.LayoutParams.MATCH_PARENT, l = dp(6)))
        root.addView(middle, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f, t = dp(10)))

        // 5. Нижняя панель управления
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = metalPanel(this@MainActivity)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        val prevBtn = makeKey("◀◀", false, 18f)
        playPauseBtn = makeKey("▶", false, 20f)
        val nextBtn = makeKey("▶▶", false, 18f)
        prevBtn.setOnClickListener { step(-1) }
        nextBtn.setOnClickListener { step(1) }
        playPauseBtn.setOnClickListener { onPlayPause() }
        controls.addView(prevBtn, lp(0, dp(52), 1f, l = dp(4), r = dp(4)))
        controls.addView(playPauseBtn, lp(0, dp(52), 1f, l = dp(4), r = dp(4)))
        controls.addView(nextBtn, lp(0, dp(52), 1f, l = dp(4), r = dp(4)))
        root.addView(controls, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, t = dp(10)))

        // Ручки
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

        setContentView(root)
        loadStations()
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
            filterKeys[i].background = keyBg(this, filterNames[i] == filter)
        }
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
        nixie.text = String.format(Locale.US, "%.1f", f)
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
        playPauseBtn.text = "❚❚"
    }

    private fun onPlayPause() {
        val s = selected
        if (s == null) {
            if (visible.isNotEmpty()) selectStation(visible[0], true)
            return
        }
        if (playingUrl == null) {
            startPlay(s)
            return
        }
        playerManager.togglePlayPause()
        isPlaying = !isPlaying
        playPauseBtn.text = if (isPlaying) "❚❚" else "▶"
    }

    private fun step(dir: Int) {
        if (visible.isEmpty()) return
        val i = visible.indexOfFirst { it.url == selected?.url }
        val n = if (i < 0) 0 else (i + dir + visible.size) % visible.size
        selectStation(visible[n], true)
    }

    override fun onDestroy() {
        handler.removeCallbacks(meterTick)
        playerManager.release()
        super.onDestroy()
    }
}

// ---------- Адаптер списка станций ----------

class StationAdapter(
    private val items: List<Station>,
    private val onClick: (Station) -> Unit
) : RecyclerView.Adapter<StationAdapter.VH>() {

    var selected: Station? = null

    class VH(
        val row: LinearLayout,
        val led: View,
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
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, ctx.dp(4), 0, ctx.dp(4)) }
        }
        val led = View(ctx).apply {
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

        holder.led.background = if (active)
            rect(ctx, pc("#FF9A2E"), 3f, pc("#FFD08A"), 1f)
        else
            rect(ctx, pc("#4A3F33"), 3f, pc("#1A120C"), 1f)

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
