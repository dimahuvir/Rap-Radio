package com.example.rapreggae

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)

        // Корневой контейнер (деревянный фон)
        val rootLayout = LinearLayout(this)
        rootLayout.orientation = LinearLayout.VERTICAL
        rootLayout.setBackgroundResource(R.drawable.wood_bg) // Используем нашу картинку
        rootLayout.setPadding(32, 64, 32, 32)

        // Заголовок (Ретро-стиль)
        val title = TextView(this)
        title.text = "RAP & REGGAE\nRADIO"
        title.setTextColor(Color.parseColor("#E6C280")) // Золотистый цвет
        title.textSize = 32f
        title.gravity = Gravity.CENTER
        title.setPadding(0, 0, 0, 32)
        rootLayout.addView(title)

        // Панель "Сейчас играет" (как на картинке)
        val displayPanel = LinearLayout(this)
        displayPanel.orientation = LinearLayout.VERTICAL
        displayPanel.setBackgroundColor(Color.parseColor("#2C1E16")) // Темно-коричневый
        displayPanel.setPadding(24, 24, 24, 24)
        displayPanel.setBackgroundResource(R.drawable.panel_bg)

        nowPlayingText = TextView(this)
        nowPlayingText.text = "STANDBY"
        nowPlayingText.setTextColor(Color.parseColor("#FF8C00")) // Оранжевый (лампочки)
        nowPlayingText.textSize = 20f
        nowPlayingText.gravity = Gravity.CENTER
        displayPanel.addView(nowPlayingText)
        rootLayout.addView(displayPanel)

        // Список станций
        val recyclerView = RecyclerView(this)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
        layoutParams.setMargins(0, 32, 0, 32)
        recyclerView.layoutParams = layoutParams
        
        adapter = StationAdapter(stations) { station ->
            nowPlayingText.text = station.name
            Toast.makeText(this, "Включаю: ${station.name}", Toast.LENGTH_SHORT).show()
            playerManager.play(station.url)
        }
        recyclerView.adapter = adapter
        rootLayout.addView(recyclerView)

        // Блок с кнопками (Пульт)
        val controlsLayout = LinearLayout(this)
        controlsLayout.orientation = LinearLayout.HORIZONTAL
        controlsLayout.gravity = Gravity.CENTER
        controlsLayout.setPadding(0, 16, 0, 16)

        val btnPrev = createButton("⏮")
        val btnPlay = createButton("▶/⏸")
        val btnNext = createButton("⏭")

        controlsLayout.addView(btnPrev)
        controlsLayout.addView(btnPlay)
        controlsLayout.addView(btnNext)

        // Обработчики кнопок
        btnPlay.setOnClickListener { playerManager.togglePlayPause() }
        btnPrev.setOnClickListener { Toast.makeText(this, "Предыдущая", Toast.LENGTH_SHORT).show() }
        btnNext.setOnClickListener { Toast.makeText(this, "Следующая", Toast.LENGTH_SHORT).show() }

        rootLayout.addView(controlsLayout)
        setContentView(rootLayout)

        loadStations()
    }

    private fun createButton(text: String): Button {
        val btn = Button(this)
        btn.text = text
        btn.textSize = 24f
        btn.setTextColor(Color.parseColor("#FF8C00"))
        val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        params.setMargins(8, 0, 8, 0)
        btn.layoutParams = params
        
        // Стилизация кнопки
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#3E2723")) // Темное дерево
        bg.setCornerRadius(16f)
        bg.setStroke(4, Color.parseColor("#E6C280")) // Золотистая рамка
        btn.background = bg
        return btn
    }

    private fun loadStations() {
        stations.clear()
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

class StationAdapter(
    private val items: List<Station>,
    private val onClick: (Station) -> Unit
) : RecyclerView.Adapter<StationAdapter.ViewHolder>() {

    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val tv = TextView(parent.context).apply {
            setPadding(32, 24, 32, 24)
            textSize = 18f
            setTextColor(Color.parseColor("#3E2723")) // Темный текст
            gravity = Gravity.CENTER_VERTICAL
            
            // Стилизация карточки станции
            val bg = GradientDrawable()
            bg.setColor(Color.parseColor("#F5E6C8")) // Бежевый цвет панели
            bg.setCornerRadius(8f)
            bg.setStroke(2, Color.parseColor("#8D6E63"))
            background = bg
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 8, 0, 8)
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
