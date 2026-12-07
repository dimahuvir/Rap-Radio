package com.example.rapreggae

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : Activity() {

    private lateinit var playerManager: PlayerManager
    private val stations = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)

        // Создаем корневой контейнер с темным фоном (как в радио)
        val rootLayout = LinearLayout(this)
        rootLayout.orientation = LinearLayout.VERTICAL
        rootLayout.setBackgroundColor(Color.parseColor("#121212"))
        rootLayout.setPadding(24, 48, 24, 24)

        // Заголовок
        val title = TextView(this)
        title.text = "RAP & REGGAE RADIO"
        title.setTextColor(Color.WHITE)
        title.textSize = 22f
        title.gravity = Gravity.CENTER
        title.setPadding(0, 0, 0, 24)
        rootLayout.addView(title)

        // Список
        val recyclerView = RecyclerView(this)
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = StationAdapter(stations) { station ->
            Toast.makeText(this, "Включаю: ${station.name}", Toast.LENGTH_SHORT).show()
            playerManager.play(station.url)
        }
        recyclerView.adapter = adapter
        rootLayout.addView(recyclerView)

        setContentView(rootLayout)

        loadStations()
    }

    private fun loadStations() {
        // Жестко задаем список проверенных станций
        stations.clear()

        // Рэп (5 станций)
        stations.add(Station("Power 105.1 (USA)", "https://stream.revma.ihrhls.com/zc1481", "USA", "Rap"))
        stations.add(Station("Skyrock (France)", "https://icecast.skyrock.net/s/rap-rnb", "France", "Rap"))
        stations.add(Station("Hot 97 (USA)", "https://playerservices.streamtheworld.com/api/livestream-redirect/WQHTFM.mp3", "USA", "Rap"))
        stations.add(Station("Rap US (Germany)", "https://ilm.stream35.radiohost.de/ilm_iloveusonlyrapradio_mp3-192", "Germany", "Rap"))
        stations.add(Station("Planet HipHop (USA)", "http://listen.mrg.fm:8100/stream", "USA", "Rap"))

        // Регги (5 станций)
        stations.add(Station("FIP Reggae (France)", "http://icecast.radiofrance.fr/fipreggae-midfi.mp3", "France", "Reggae"))
        stations.add(Station("Zip FM (Jamaica)", "http://stream.zipfm.net:8000/zipfm.mp3", "Jamaica", "Reggae"))
        stations.add(Station("Irie FM (Jamaica)", "http://iriefm.net:8000/iriefm.mp3", "Jamaica", "Reggae"))
        stations.add(Station("Rastapuls (Germany)", "http://radio.rastapuls.com:8000/rastapuls", "Germany", "Reggae"))
        stations.add(Station("La Grosse Radio (France)", "http://hd.lagrosseradio.info/lagrosseradio-reggae-192.mp3", "France", "Reggae"))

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
            setPadding(32, 32, 32, 32)
            textSize = 18f
            setTextColor(Color.WHITE)
            // Добавляем разделительную линию снизу
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 8)
            layoutParams = params
        }
        return ViewHolder(tv)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val station = items[position]
        // Показываем название и страну, как в нормальном радио
        holder.textView.text = "${station.name}\n${station.country} · ${station.genre}"
        holder.textView.setOnClickListener { onClick(station) }
    }

    override fun getItemCount() = items.size
}
