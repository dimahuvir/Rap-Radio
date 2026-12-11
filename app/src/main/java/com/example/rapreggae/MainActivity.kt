package com.example.rapreggae

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : Activity() {

    private lateinit var playerManager: PlayerManager
    private val stations = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter
    private lateinit var nowPlayingText: TextView
    private lateinit var playBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerManager = PlayerManager(this)
        nowPlayingText = findViewById(R.id.tvNowPlaying)
        playBtn = findViewById(R.id.btnPlay)

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = StationAdapter(stations) { station ->
            nowPlayingText.text = station.name
            playerManager.play(station.url)
            playBtn.text = "⏸"
        }
        recyclerView.adapter = adapter

        playBtn.setOnClickListener {
            playerManager.togglePlayPause()
            playBtn.text = if (playBtn.text == "▶") "⏸" else "▶"
        }

        // Кнопки переключения (пока просто затычки, чтобы не было вылетов)
        findViewById<Button>(R.id.btnPrev).setOnClickListener { 
            // Логика предыдущей станции
        }
        findViewById<Button>(R.id.btnNext).setOnClickListener { 
            // Логика следующей станции
        }

        loadStations()
    }

    private fun loadStations() {
        stations.clear()
        // Рэп
        stations.add(Station("POWER 105.1", "http://listen.181fm.com/181-oldschool_128k.mp3", "USA", "Rap"))
        stations.add(Station("SKYROCK", "http://icecast.skyrock.net/s/natio_mp3_128k", "France", "Rap"))
        stations.add(Station("HOT 97", "https://listen.181fm.com/181-beat_128k.mp3", "USA", "Rap"))
        stations.add(Station("RAP US", "http://streams.90s90s.de/hiphop/mp3-192/streams.90s90s.de/", "Germany", "Rap"))
        stations.add(Station("PLANET HIPHOP", "http://deutschrap.stream.laut.fm/deutschrap", "Germany", "Rap"))

        // Регги
        stations.add(Station("FIP REGGAE", "http://hd.lagrosseradio.info/lagrosseradio-reggae-192.mp3", "France", "Reggae"))
        stations.add(Station("ZIP FM", "https://maggie.torontocast.com:2020/stream/reggaechillcafe", "Jamaica", "Reggae"))
        stations.add(Station("IRIE FM", "http://origin-rastamusic.streamguys1.com/rastamusic.mp3", "Jamaica", "Reggae"))
        stations.add(Station("ALPHA BOYS", "http://alphaboys-live.streamguys1.com/alphaboys.mp3", "Jamaica", "Reggae"))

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

    class ViewHolder(val container: LinearLayout, val btnIndicator: View, val textView: TextView) : RecyclerView.ViewHolder(container)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val context = parent.context
        val container = LinearLayout(context)
        container.orientation = LinearLayout.HORIZONTAL
        container.gravity = Gravity.CENTER_VERTICAL
        container.setPadding(16, 16, 16, 16)
        
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        container.layoutParams = params

        // Переключатель (слева)
        val indicator = View(context)
        indicator.setBackgroundColor(Color.parseColor("#5D4037"))
        val indParams = LinearLayout.LayoutParams(40, 80)
        indParams.setMargins(0, 0, 16, 0)
        indicator.layoutParams = indParams

        // Текст
        val tv = TextView(context)
        tv.setPadding(16, 16, 16, 16)
        tv.textSize = 16f
        tv.typeface = Typeface.create("serif", Typeface.BOLD)
        tv.setTextColor(Color.parseColor("#3E2723"))
        val tvParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        tv.layoutParams = tvParams

        container.addView(indicator)
        container.addView(tv)

        return ViewHolder(container, indicator, tv)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val station = items[position]
        
        // Красим карточку в зависимости от жанра
        if (station.genre == "Reggae") {
            holder.container.setBackgroundResource(R.drawable.station_item_bg_reggae)
            holder.btnIndicator.setBackgroundColor(Color.parseColor("#2E7D32")) // Зеленый свет
        } else {
            holder.container.setBackgroundResource(R.drawable.station_item_bg)
            holder.btnIndicator.setBackgroundColor(Color.parseColor("#E65100")) // Оранжевый свет
        }

        holder.textView.text = "${station.name}\n${station.genre}"
        holder.container.setOnClickListener { onClick(station) }
    }

    override fun getItemCount() = items.size
}
