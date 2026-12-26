package com.iadigital.snakeclassic

import android.media.AudioManager
import android.media.ToneGenerator

/** Small synthesized monophonic-style effects; no copyrighted recordings or assets. */
internal class SnakeSound(enabled: Boolean = true) {
    private val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 45)
    var enabled: Boolean = enabled

    fun food() = play(ToneGenerator.TONE_PROP_BEEP, 75)
    fun bonus() = play(ToneGenerator.TONE_PROP_ACK, 130)
    fun crash() = play(ToneGenerator.TONE_PROP_NACK, 220)

    private fun play(tone: Int, durationMs: Int) {
        if (enabled) generator.startTone(tone, durationMs)
    }

    fun release() = generator.release()
}
