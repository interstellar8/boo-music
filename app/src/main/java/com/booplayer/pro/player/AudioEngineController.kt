package com.booplayer.pro.player

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build

class AudioEngineController(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    var isPlaying: Boolean = false
        private set

    var playbackSpeed: Float = 1.0f
        private set

    var pointAMs: Long? = null
    var pointBMs: Long? = null

    fun playUri(uri: Uri, onCompletion: () -> Unit) {
        releasePlayer()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                setOnCompletionListener {
                    this@AudioEngineController.isPlaying = false
                    onCompletion()
                }
            }
            mediaPlayer = mp
            setupAudioEffects(mp.audioSessionId)
            applySpeed(playbackSpeed)
            mp.start()
            isPlaying = true
        } catch (e: Exception) {
            e.printStackTrace()
            isPlaying = false
        }
    }

    private fun setupAudioEffects(sessionId: Int) {
        try {
            equalizer?.release()
            bassBoost?.release()
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
            bassBoost = BassBoost(0, sessionId).apply {
                enabled = true
                setStrength(350)
            }
        } catch (_: Exception) {
        }
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        try {
            equalizer?.let { eq ->
                if (bandIndex < eq.numberOfBands) {
                    val range = eq.bandLevelRange
                    val clamped = levelMb.coerceIn(range[0], range[1])
                    eq.setBandLevel(bandIndex, clamped)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun resetEqualizer() {
        try {
            equalizer?.let { eq ->
                for (i in 0 until eq.numberOfBands) {
                    eq.setBandLevel(i.toShort(), 0)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            mp.pause()
            isPlaying = false
        } else {
            mp.start()
            isPlaying = true
        }
    }

    fun seekTo(ms: Long) {
        try {
            mediaPlayer?.seekTo(ms.toInt().coerceAtLeast(0))
        } catch (_: Exception) {
        }
    }

    fun getCurrentPositionMs(): Long {
        return try {
            mediaPlayer?.currentPosition?.toLong() ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun getDurationMs(): Long {
        return try {
            mediaPlayer?.duration?.toLong() ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun applySpeed(speed: Float) {
        playbackSpeed = speed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                mediaPlayer?.let { mp ->
                    val params = mp.playbackParams ?: PlaybackParams()
                    params.speed = speed
                    mp.playbackParams = params
                }
            } catch (_: Exception) {
            }
        }
    }

    fun checkAbLoop() {
        val a = pointAMs
        val b = pointBMs
        if (a != null && b != null && b > a && isPlaying) {
            val pos = getCurrentPositionMs()
            if (pos >= b) {
                seekTo(a)
            }
        }
    }

    fun clearAbLoop() {
        pointAMs = null
        pointBMs = null
    }

    private fun releasePlayer() {
        try {
            equalizer?.release()
            bassBoost?.release()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        mediaPlayer = null
        isPlaying = false
    }

    fun destroy() {
        releasePlayer()
    }
}
