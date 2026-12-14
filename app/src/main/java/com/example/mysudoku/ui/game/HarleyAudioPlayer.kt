package com.example.mysudoku.ui.game

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import androidx.annotation.MainThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.mysudoku.domain.GameMusic
import java.io.FileNotFoundException
import java.io.IOException

@MainThread
internal class HarleyAudioPlayer(
    context: Context,
    private val openAsset: (String) -> AssetFileDescriptor = context.assets::openFd,
) {
    private enum class Channel { ENGINE, MUSIC }

    private val players = mutableMapOf<Channel, MediaPlayer>()
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop()
        }
        .build()
    private var hasFocus = false
    private var remainingEnginePlays = 0

    var isActive by mutableStateOf(false)
        private set

    fun revEngine() {
        if (Channel.ENGINE !in players) playAsset(Channel.ENGINE, "harley_rev.wav")
        if (Channel.ENGINE in players) remainingEnginePlays += ENGINE_PLAYS_PER_GROUP
    }

    fun playMusic(music: GameMusic) {
        val filename = when (music) {
            GameMusic.START -> "cocaine.mp3"
            GameMusic.FINAL_STRETCH -> "allumer_le_feu.mp3"
            GameMusic.VICTORY -> "we_are_the_champions.mp3"
        }
        if (!playAsset(Channel.MUSIC, filename) && music == GameMusic.VICTORY) {
            players[Channel.MUSIC]?.let { finish(Channel.MUSIC, it) }
        }
    }

    fun stop() {
        remainingEnginePlays = 0
        players.values.forEach(MediaPlayer::release)
        players.clear()
        updatePlaybackState()
    }

    private fun playAsset(channel: Channel, filename: String): Boolean = try {
        openAsset("harley_audio/$filename").use { asset -> play(channel, asset) }
        true
    } catch (_: FileNotFoundException) {
        false
    } catch (error: IOException) {
        Log.w(TAG, "Unable to read Harley sound $filename", error)
        false
    }

    private fun play(channel: Channel, source: AssetFileDescriptor) {
        val player = MediaPlayer()
        players.put(channel, player)?.release()
        try {
            player.setAudioAttributes(attributes)
            player.setDataSource(source.fileDescriptor, source.startOffset, source.length)
            player.setOnPreparedListener { prepared ->
                if (players[channel] != prepared) return@setOnPreparedListener
                if (!hasFocus) hasFocus = audioManager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                if (hasFocus) {
                    startPlayback(channel, prepared)
                } else {
                    finish(channel, prepared)
                }
            }
            player.setOnCompletionListener { completePlayback(channel, it) }
            player.setOnErrorListener { failed, code, detail ->
                Log.w(TAG, "Harley sound playback failed ($code, $detail)")
                finish(channel, failed)
                true
            }
            player.prepareAsync()
            updatePlaybackState()
        } catch (error: IOException) {
            Log.w(TAG, "Unable to open Harley sound", error)
            finish(channel, player)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Unable to prepare Harley sound", error)
            finish(channel, player)
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Unable to prepare Harley sound", error)
            finish(channel, player)
        }
    }

    private fun startPlayback(channel: Channel, player: MediaPlayer) {
        try {
            if (channel == Channel.MUSIC) player.setVolume(0.72f, 0.72f)
            player.start()
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Unable to start Harley sound", error)
            finish(channel, player)
        }
    }

    private fun completePlayback(channel: Channel, player: MediaPlayer) {
        if (players[channel] != player) return
        if (channel == Channel.ENGINE) {
            remainingEnginePlays--
            if (remainingEnginePlays > 0) {
                startPlayback(channel, player)
                return
            }
        }
        finish(channel, player)
    }

    private fun finish(channel: Channel, player: MediaPlayer) {
        if (players[channel] != player) return
        players.remove(channel)
        if (channel == Channel.ENGINE) remainingEnginePlays = 0
        player.release()
        updatePlaybackState()
    }

    private fun updatePlaybackState() {
        isActive = players.isNotEmpty()
        if (!isActive && hasFocus) {
            hasFocus = false
            audioManager.abandonAudioFocusRequest(focus)
        }
    }

    private companion object {
        const val ENGINE_PLAYS_PER_GROUP = 2
        const val TAG = "HarleyAudioPlayer"
    }
}
