package com.iadigital.snakeclassic

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Small synthesized monophonic keypad/game bleeps.
 * Uses Android AudioTrack directly; no ToneGenerator preset dependency
 * and no copyrighted Nokia recording is bundled.
 */
internal class NokiaSoundEngine {
    enum class Cue { KEY, FOOD, BONUS, CRASH, VICTORY }

    private data class Note(val hz: Double, val durationMs: Int, val volume: Double = 0.24)

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "IA-Snake-Audio").apply { priority = Thread.NORM_PRIORITY }
    }
    @Volatile private var released = false
    private val sampleRate = 22_050

    fun play(cue: Cue) {
        if (released) return
        try {
            executor.execute {
                if (!released) playNow(notesFor(cue))
            }
        } catch (_: IllegalStateException) {
            // The view was detached while an audio event was being queued.
        }
    }

    private fun notesFor(cue: Cue): List<Note> = when (cue) {
        Cue.KEY -> listOf(Note(920.0, 24, 0.15))
        Cue.FOOD -> listOf(Note(880.0, 48), Note(1175.0, 65))
        Cue.BONUS -> listOf(Note(1047.0, 55), Note(1397.0, 55), Note(1760.0, 90))
        Cue.CRASH -> listOf(Note(620.0, 90), Note(415.0, 110), Note(250.0, 170))
        // Original celebratory chiptune-style fanfare, synthesized locally.
        Cue.VICTORY -> listOf(Note(784.0, 100), Note(988.0, 100), Note(1175.0, 140), Note(1568.0, 180), Note(1175.0, 100), Note(1568.0, 260))
    }

    private fun playNow(notes: List<Note>) {
        val pcm = synthesize(notes)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Exception) {
            return
        }

        try {
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            if (!released) {
                track.play()
                Thread.sleep(notes.sumOf { it.durationMs }.toLong() + 80L)
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
            // Audio is optional on devices where the output route is unavailable.
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            } catch (_: Exception) { }
            track.release()
        }
    }

    private fun synthesize(notes: List<Note>): ShortArray {
        val gapSamples = sampleRate / 100
        val total = notes.sumOf { sampleRate * it.durationMs / 1000 } +
            gapSamples * (notes.size - 1)
        val output = ShortArray(total)
        var offset = 0
        notes.forEach { note ->
            val count = sampleRate * note.durationMs / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val wave = if (sin(2.0 * PI * note.hz * t) >= 0.0) 1.0 else -1.0
                val attack = (i / (sampleRate * 0.004)).coerceAtMost(1.0)
                val release = ((count - i) / (sampleRate * 0.012)).coerceAtMost(1.0).toDouble()
                val envelope = minOf(attack, release)
                output[offset + i] = (wave * note.volume * envelope * Short.MAX_VALUE).toInt().toShort()
            }
            offset += count + gapSamples
        }
        return output
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }
}
