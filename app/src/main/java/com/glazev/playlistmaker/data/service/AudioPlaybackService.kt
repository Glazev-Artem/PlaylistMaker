package com.glazev.playlistmaker.data.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Binder
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.glazev.playlistmaker.R
import com.glazev.playlistmaker.domain.api.AudioPlayback
import com.glazev.playlistmaker.domain.api.PlaybackState
import com.glazev.playlistmaker.domain.api.PlaybackState.Status
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class AudioPlaybackService : Service(), AudioPlayback {

    inner class PlaybackBinder : Binder() {
        fun getService(): AudioPlaybackService = this@AudioPlaybackService
    }

    private val binder = PlaybackBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val playbackState = MutableStateFlow(PlaybackState())
    private val state = playbackState.asStateFlow()
    private var progressJob: Job? = null
    private lateinit var player: MediaPlayer
    private var previewUrl: String? = null
    private var artistName = ""
    private var trackName = ""
    private var isInForeground = false

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            PLAYBACK_CHANNEL_ID,
            getString(R.string.playback_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setOnPreparedListener {
                playbackState.value = PlaybackState(Status.READY)
            }
            setOnCompletionListener {
                finishPlayback(PlaybackState(Status.READY))
            }
            setOnErrorListener { _, _, _ ->
                finishPlayback(PlaybackState())
                true
            }
        }
    }

    override fun onBind(intent: Intent): IBinder {
        previewUrl = intent.getStringExtra(EXTRA_PREVIEW_URL)
        artistName = intent.getStringExtra(EXTRA_ARTIST_NAME).orEmpty()
        trackName = intent.getStringExtra(EXTRA_TRACK_NAME).orEmpty()
        previewUrl?.takeIf { it.isNotBlank() }?.let(::preparePlayback)
        return binder
    }

    private fun preparePlayback(url: String) {
        try {
            player.setDataSource(url)
            player.prepareAsync()
        } catch (_: IOException) {
            finishPlayback(PlaybackState())
        } catch (_: IllegalArgumentException) {
            finishPlayback(PlaybackState())
        }
    }

    override fun getPlaybackState() = state

    override fun startPlayback() {
        val currentState = playbackState.value
        if (currentState.status != Status.READY && currentState.status != Status.PAUSED) return
        player.start()
        playbackState.value = currentState.copy(status = Status.PLAYING)
        progressJob = serviceScope.launch {
            while (true) {
                delay(PROGRESS_INTERVAL_MILLIS)
                playbackState.value = PlaybackState(Status.PLAYING, player.currentPosition)
            }
        }
    }

    override fun pausePlayback() {
        if (playbackState.value.status != Status.PLAYING) return
        player.pause()
        finishPlayback(PlaybackState(Status.PAUSED, player.currentPosition))
    }

    private fun finishPlayback(state: PlaybackState) {
        progressJob?.cancel()
        progressJob = null
        hideForegroundNotification()
        playbackState.value = state
    }

    override fun showForegroundNotification() {
        if (isInForeground || playbackState.value.status != Status.PLAYING) return
        val notification = NotificationCompat.Builder(this, PLAYBACK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_library_24)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.playback_notification_text, artistName, trackName))
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        ServiceCompat.startForeground(
            this,
            PLAYBACK_NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        isInForeground = true
    }

    override fun hideForegroundNotification() {
        if (!isInForeground) return
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isInForeground = false
    }

    override fun onDestroy() {
        serviceScope.cancel()
        hideForegroundNotification()
        player.release()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PREVIEW_URL = "preview_url"
        const val EXTRA_ARTIST_NAME = "artist_name"
        const val EXTRA_TRACK_NAME = "track_name"

        private const val PLAYBACK_CHANNEL_ID = "audio_playback"
        private const val PLAYBACK_NOTIFICATION_ID = 1
        private const val PROGRESS_INTERVAL_MILLIS = 300L
    }
}
