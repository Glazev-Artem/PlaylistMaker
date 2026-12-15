package com.glazev.playlistmaker.domain.api

import kotlinx.coroutines.flow.StateFlow

interface AudioPlayback {
    fun startPlayback()
    fun pausePlayback()
    fun getPlaybackState(): StateFlow<PlaybackState>
    fun showForegroundNotification()
    fun hideForegroundNotification()
}

data class PlaybackState(
    val status: Status = Status.UNAVAILABLE,
    val positionMillis: Int = 0
) {
    enum class Status {
        UNAVAILABLE,
        READY,
        PLAYING,
        PAUSED
    }
}
