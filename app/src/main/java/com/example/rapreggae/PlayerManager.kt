package com.example.rapreggae

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class PlayerManager(context: Context) {
    private val player = ExoPlayer.Builder(context).build()

    // Добавляем слушатель ошибок, чтобы приложение не падало
    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Просто игнорируем ошибку, приложение продолжит работать
            }
        })
    }

    fun play(url: String) {
        try {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.play()
        } catch (e: Exception) {
            // Если что-то пошло не так на этапе подготовки, не падаем
        }
    }

    fun stop() {
        player.stop()
    }

    fun release() {
        player.release()
    }
}
