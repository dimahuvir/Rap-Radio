package com.example.rapreggae

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

class MainActivity : AppCompatActivity() {

    private lateinit var playerManager: PlayerManager
    private val stations = mutableListOf<Station>()
    private lateinit var adapter: StationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)

        val recyclerView = RecyclerView(this)
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = StationAdapter(stations) { station ->
            Toast.makeText(this, "Playing: ${station.name}", Toast.LENGTH_SHORT).show()
            playerManager.play(station.url)
        }
        recyclerView.adapter = adapter
        setContentView(recyclerView)

        loadStations()
    }

    private fun loadStations() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Запрос рэп-станций
                val rapJson = fetchStations("rap")
                // Запрос регги-станций
                val reggaeJson = fetchStations("reggae")

                withContext(Dispatchers.Main) {
                    stations.clear()
                    stations.addAll(parseStations(rapJson, "rap").take(10))
                    stations.addAll(parseStations(reggaeJson, "reggae").take(10))
                    adapter.notifyDataSetChanged()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Load failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun fetchStations(tag: String): String {
        val client = OkHttpClient()
        val url = "https://de1.api.radio-browser.info/json/stations/bytag/$tag?limit=20&hidebroken=true"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            return response.body?.string() ?: ""
        }
    }

    private fun parseStations(json: String, genre: String): List<Station> {
        val list = mutableListOf<Station>()
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val url = obj.optString("url_resolved", "")
            if (url.isNotEmpty()) {
                list.add(
                    Station(
                        name = obj.optString("name", "Unknown"),
                        url = url,
                        country = obj.optString("country", ""),
                        genre = genre
                    )
                )
            }
        }
        return list
    }

    override fun onDestroy() {
        playerManager.release()
        super.onDestroy()
    }
}

// Простой адаптер
class StationAdapter(
    private val items: List<Station>,
    private val onClick: (Station) -> Unit
) : RecyclerView.Adapter<StationAdapter.ViewHolder>() {

    class ViewHolder(val textView: android.widget.TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
        val tv = android.widget.TextView(parent.context).apply {
            setPadding(32, 32, 32, 32)
            textSize = 16f
        }
        return ViewHolder(tv)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val station = items[position]
        holder.textView.text = "${station.name} (${station.country})"
        holder.textView.setOnClickListener { onClick(station) }
    }

    override fun getItemCount() = items.size
}
