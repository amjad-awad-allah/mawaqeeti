package com.amjad.mawaqeeti.notification

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The iqama sound: three rising bell notes, twice.
 *
 * It is calculated once and kept in the cache, so the app needs no extra sound file.
 */
object IqamaChime {

    private const val RATE = 22_050
    private const val NOTE_GAP = 0.32
    private const val ROUND_GAP = 1.7
    private const val LENGTH = 4.4
    private const val HEADER_BYTES = 44
    private val NOTES = doubleArrayOf(659.26, 783.99, 1046.50)

    /** Returns null if the device has no room for the file. */
    fun file(context: Context): File? {
        val file = File(context.cacheDir, "iqama-1.wav")
        if (file.length() > HEADER_BYTES) return file
        return try {
            // Renamed at the end, so that a half-written file is never played
            val part = File(context.cacheDir, "iqama.part")
            part.writeBytes(wav())
            file.takeIf { part.renameTo(it) }
        } catch (e: IOException) {
            Log.e("Mawaqeeti", "Cannot store the iqama chime: ${e.message}")
            null
        }
    }

    /** 16-bit mono WAV. */
    fun wav(): ByteArray {
        val samples = samples()
        val dataBytes = samples.size * 2
        val out = ByteBuffer.allocate(HEADER_BYTES + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray()).putInt(HEADER_BYTES - 8 + dataBytes).put("WAVE".toByteArray())
        out.put("fmt ".toByteArray()).putInt(16)
            .putShort(1) // PCM
            .putShort(1) // mono
            .putInt(RATE).putInt(RATE * 2)
            .putShort(2).putShort(16)
        out.put("data".toByteArray()).putInt(dataBytes)
        samples.forEach { out.putShort((it * Short.MAX_VALUE).toInt().toShort()) }
        return out.array()
    }

    private fun samples(): DoubleArray {
        val mix = DoubleArray((LENGTH * RATE).toInt())
        for (round in 0..1) {
            NOTES.forEachIndexed { index, frequency ->
                addBell(mix, start = round * ROUND_GAP + index * NOTE_GAP, frequency = frequency)
            }
        }
        val fade = RATE / 5
        for (i in 0 until fade) mix[mix.lastIndex - i] *= i / fade.toDouble()

        val peak = mix.maxOf { abs(it) }
        for (i in mix.indices) mix[i] *= 0.85 / peak
        return mix
    }

    private fun addBell(mix: DoubleArray, start: Double, frequency: Double) {
        val first = (start * RATE).toInt()
        for (i in first until mix.size) {
            val t = (i - first) / RATE.toDouble()
            val angle = 2 * PI * frequency * t
            // The overtones fade faster than the note itself, as in a real bell
            val tone = sin(angle) * exp(-2.6 * t) +
                0.45 * sin(2 * angle) * exp(-4.5 * t) +
                0.2 * sin(3.01 * angle) * exp(-7.0 * t)
            mix[i] += tone * min(1.0, t / 0.004)
        }
    }
}
