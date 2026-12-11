package com.example.rapreggae

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : Activity() {

    private lateinit var playerManager: PlayerManager
    private val stations = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter
    private lateinit var nowPlayingText: TextView
    private lateinit var playPauseBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)

        val rootLayout = LinearLayout(this)
        rootLayout.orientation = LinearLayout.VERTICAL
        rootLayout.setBackgroundResource(R.drawable.wood_bg)
        rootLayout.setPadding(32, 48, 32, 24)

        val title = TextView(this)
        title.text = "RAP & REGGAE\nRADIO"
        title.setTextColor(Color.parseColor("#E6C280"))
        title.textSize = 28f
        title.typeface = Typeface.create("serif", Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.setPadding(0, 0, 0, 20)
        rootLayout.addView(title)

        val displayPanel = LinearLayout(this)
        displayPanel.orientation = LinearLayout.VERTICAL
        displayPanel.background = getDrawable(R.drawable.radio_panel_bg)
        displayPanel.setPadding(20, 16, 20, 16)

        nowPlayingText = TextView(this)
        nowPlayingText.text = "STANDBY"
        nowPlayingText.setTextColor(Color.parseColor("#FF8C00"))
        nowPlayingText.textSize = 20f
        nowPlayingText.typeface = Typeface.MONOSPACE
        nowPlayingText.gravity = Gravity.CENTER

        displayPanel.addView(nowPlayingText)
        val displayParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        displayParams.setMargins(0, 0, 0, 20)
        displayPanel.layoutParams = displayParams
        rootLayout.addView(displayPanel)

        val recyclerView = RecyclerView(this)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val listParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
        recyclerView.layoutParams = listParams

        adapter = StationAdapter(stations) { station ->
            nowPlayingText.text = station.name
            playerManager.play(station.url)
            playPauseBtn.text = "⏸"
        }
        recyclerView.adapter = adapter
        rootLayout.addView(recyclerView)

        val controlsLayout = LinearLayout(this)
        controlsLayout.orientation = LinearLayout.HORIZONTAL
        controlsLayout.gravity = Gravity.CENTER

        playPauseBtn = Button(this)
        playPauseBtn.text = "▶"
        playPauseBtn.textSize = 24f
        playPauseBtn.setTextColor(Color.parseColor("#E6C280"))
        playPauseBtn.background = getDrawable(R.drawable.button_3d)
        val btnParams = LinearLayout.LayoutParams(120, 120)
        btnParams.setMargins(16, 0, 16, 0)
        playPauseBtn.layoutParams = btnParams

        playPauseBtn.setOnClickListener {
            playerManager.togglePlayPause()
            playPauseBtn.text = if (playPauseBtn.text == "▶") "⏸" else "▶"
        }

        controlsLayout.addView(playPauseBtn)

        // Подпись by TBBG под пультом управления
        val signature = TextView(this)
        signature.text = "by TBBG"
        signature.setTextColor(Color.parseColor("#E6C280"))
        signature.textSize = 12f
        signature.alpha = 0.8f
        signature.gravity = Gravity.CENTER
        signature.setPadding(0, 12, 0, 4)

        rootLayout.addView(controlsLayout)
        rootLayout.addView(signature)

        setContentView(rootLayout)
        loadStations()
    }

    private fun loadStations() {
        stations.clear()
        // Секция 1: Локальная музыка (если добавлены файлы в res/raw)
        stations.add(Station("TRACK 01 (Local)", "android.resource://" + packageName + "/" + R.raw.track_01, "Local", "Rec"))
        stations.add(Station("TRACK 02 (Local)", "android.resource://" + packageName + "/" + R.raw.track_02, "Local", "Rec"))

        // Секция 2: Рэп (проверенные потоки)
        stations.add(Station("181.FM OLD SCHOOL", "http://listen.181fm.com/181-oldschool_128k.mp3", "USA", "Rap"))
        stations.add(Station("SKYROCK RAP/R&B", "http://icecast.skyrock.net/s/natio_mp3_128k", "France", "Rap"))
        stations.add(Station("181.FM THE BEAT", "https://listen.181fm.com/181-beat_128k.mp3", "USA", "Rap"))
        stations.add(Station("90S90S HIPHOP", "http://streams.90s90s.de/hiphop/mp3-192/streams.90s90s.de/", "Germany", "Rap"))
        stations.add(Station("DEUTSCHRAP", "http://deutschrap.stream.laut.fm/deutschrap", "Germany", "Rap"))

        // Секция 3: Регги (проверенные потоки)
        stations.add(Station("LA GROSSE RADIO REGGAE", "http://hd.lagrosseradio.info/lagrosseradio-reggae-192.mp3", "France", "Reggae"))
        stations.add(Station("REGGAE CHILL CAFE", "https://maggie.torontocast.com:2020/stream/reggaechillcafe", "Canada", "Reggae"))
        stations.add(Station("RASTAMUSIC", "http://origin-rastamusic.streamguys1.com/rastamusic.mp3", "USA", "Reggae"))
        stations.add(Station("ALPHA BOYS SCHOOL", "http://alphaboys-live.streamguys1.com/alphaboys.mp3", "Jamaica", "Reggae"))
        stations.add(Station("FIP REGGAE", "http://icecast.radiofrance.fr/fipreggae-hifi.aac", "France", "Reggae"))

        adapter.notifyDataSetChanged()
    }

    override fun onDestroy() {
        playerManager.release()
        super.onDestroy()
    }
}

class StationAdapter(
    private val items: List<Station>,
    private val onClick: (Station) -> Unit
) : RecyclerView.Adapter<StationAdapter.ViewHolder>() {

    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val tv = TextView(parent.context).apply {
            setPadding(32, 24, 32, 24)
            textSize = 16f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(Color.parseColor("#3E2723"))
            gravity = Gravity.CENTER_VERTICAL
            background = parent.context.getDrawable(R.drawable.station_item_bg)
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 10, 0, 10)
            layoutParams = params
        }
        return ViewHolder(tv)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val station = items[position]
        holder.textView.text = "${station.name}\n${station.genre} · ${station.country}"
        holder.textView.setOnClickListener { onClick(station) }
    }

    override fun getItemCount() = items.size
}
