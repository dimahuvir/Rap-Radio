package com.example.rapreggae

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class PlayerManager(context: Context) {
    private val player = ExoPlayer.Builder(context).build()
    private var currentUrl: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Автоматическое переподключение к станции при сбое потока
                currentUrl?.let {
                    player.setMediaItem(MediaItem.fromUri(it))
                    player.prepare()
                    player.play()
                }
            }
        })
    }

    fun play(url: String) {
        try {
            currentUrl = url
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.play()
        } catch (e: Exception) {}
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun release() {
        player.release()
    }
}
