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

        // 1. Корневой фон (Дерево)
        val rootLayout = LinearLayout(this)
        rootLayout.orientation = LinearLayout.VERTICAL
        // ВАЖНО: Убедись, что картинка wood_bg.jpg лежит в res/drawable
        rootLayout.setBackgroundResource(R.drawable.wood_bg) 
        rootLayout.setPadding(32, 48, 32, 32)

        // 2. Заголовок (Золотой ретро-шрифт)
        val title = TextView(this)
        title.text = "RAP & REGGAE\nRADIO"
        title.setTextColor(Color.parseColor("#E6C280"))
        title.textSize = 28f
        title.typeface = Typeface.create("serif", Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.setPadding(0, 0, 0, 24)
        rootLayout.addView(title)

        // 3. Панель дисплея (Где отображается название станции)
        val displayPanel = LinearLayout(this)
        displayPanel.orientation = LinearLayout.VERTICAL
        displayPanel.background = getDrawable(R.drawable.radio_panel_bg)
        displayPanel.setPadding(24, 24, 24, 24)
        
        val displayLabel = TextView(this)
        displayLabel.text = "STATION DISPLAY"
        displayLabel.setTextColor(Color.parseColor("#8D6E63"))
        displayLabel.textSize = 12f
        displayLabel.gravity = Gravity.CENTER
        
        nowPlayingText = TextView(this)
        nowPlayingText.text = "STANDBY"
        nowPlayingText.setTextColor(Color.parseColor("#FF8C00")) // Оранжевый (как на фото)
        nowPlayingText.textSize = 22f
        nowPlayingText.typeface = Typeface.MONOSPACE // Шрифт как на цифровом табло
        nowPlayingText.gravity = Gravity.CENTER
        nowPlayingText.setPadding(0, 8, 0, 0)

        displayPanel.addView(displayLabel)
        displayPanel.addView(nowPlayingText)
        
        val displayParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        displayParams.setMargins(0, 0, 0, 24)
        displayPanel.layoutParams = displayParams
        rootLayout.addView(displayPanel)

        // 4. Список станций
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
        }
        recyclerView.adapter = adapter
        rootLayout.addView(recyclerView)

        // 5. Пульт управления (Внизу)
        val controlsLayout = LinearLayout(this)
        controlsLayout.orientation = LinearLayout.HORIZONTAL
        controlsLayout.gravity = Gravity.CENTER
        controlsLayout.setPadding(0, 16, 0, 0)

        // Кнопка Play/Pause (объемная)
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
            if (playPauseBtn.text == "▶") {
                playPauseBtn.text = "⏸"
            } else {
                playPauseBtn.text = "▶"
            }
        }

        controlsLayout.addView(playPauseBtn)
        rootLayout.addView(controlsLayout)

        setContentView(rootLayout)
        loadStations()
    }

    private fun loadStations() {
        stations.clear()
        // 10 станций (5 рэп, 5 регги)
        stations.add(Station("POWER 105.1 (USA)", "https://stream.revma.ihrhls.com/zc1481", "USA", "Rap"))
        stations.add(Station("SKYROCK (FRANCE)", "https://icecast.skyrock.net/s/rap-rnb", "France", "Rap"))
        stations.add(Station("HOT 97 (USA)", "https://playerservices.streamtheworld.com/api/livestream-redirect/WQHTFM.mp3", "USA", "Rap"))
        stations.add(Station("RAP US (GERMANY)", "https://ilm.stream35.radiohost.de/ilm_iloveusonlyrapradio_mp3-192", "Germany", "Rap"))
        stations.add(Station("PLANET HIPHOP (USA)", "http://listen.mrg.fm:8100/stream", "USA", "Rap"))

        stations.add(Station("FIP REGGAE (FRANCE)", "http://icecast.radiofrance.fr/fipreggae-midfi.mp3", "France", "Reggae"))
        stations.add(Station("ZIP FM (JAMAICA)", "http://stream.zipfm.net:8000/zipfm.mp3", "Jamaica", "Reggae"))
        stations.add(Station("IRIE FM (JAMAICA)", "http://iriefm.net:8000/iriefm.mp3", "Jamaica", "Reggae"))
        stations.add(Station("RASTAPULS (GERMANY)", "http://radio.rastapuls.com:8000/rastapuls", "Germany", "Reggae"))
        stations.add(Station("LA GROSSE RADIO (FRANCE)", "http://hd.lagrosseradio.info/lagrosseradio-reggae-192.mp3", "France", "Reggae"))

        adapter.notifyDataSetChanged()
    }

    override fun onDestroy() {
        playerManager.release()
        super.onDestroy()
    }
}

// Адаптер для списка станций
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
            
            // Применяем объемный фон для карточки
            background = parent.context.getDrawable(R.drawable.station_item_bg)
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 12, 0, 12)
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
