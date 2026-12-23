package com.amjad.mawaqeeti.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class IqamaChimeTest {

    private val wav = IqamaChime.wav()
    private val header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
    private val samples = ShortArray((wav.size - 44) / 2) { header.getShort(44 + it * 2) }
    private val rate = header.getInt(24)

    @Test
    fun `header describes the sound that follows`() {
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVEfmt ", String(wav, 8, 8))
        assertEquals("data", String(wav, 36, 4))
        assertEquals(wav.size - 8, header.getInt(4))
        assertEquals(wav.size - 44, header.getInt(40))
        assertEquals(rate * 2, header.getInt(28))
        assertEquals(4.4, samples.size / rate.toDouble(), 0.01)
    }

    @Test
    fun `chime is loud but not distorted and ends in silence`() {
        val peak = samples.maxOf { abs(it.toInt()) }
        assertTrue("peak $peak", peak in 25_000..32_000)
        assertTrue(samples.takeLast(50).all { abs(it.toInt()) < 50 })
    }

    @Test
    fun `chime rings twice`() {
        fun loudness(from: Double) = samples.drop((from * rate).toInt()).take(rate / 10).maxOf { abs(it.toInt()) }
        assertTrue(loudness(1.7) > 1.5 * loudness(1.55))
    }
}
