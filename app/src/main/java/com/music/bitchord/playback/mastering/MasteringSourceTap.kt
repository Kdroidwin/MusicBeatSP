package com.music.bitchord.playback.mastering

import androidx.media3.common.util.UnstableApi
import com.music.bitchord.data.settings.AppSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Read-only tap on decoded PCM. Feeds dynamic range, and also the output meters
 * when the processor chain is skipped (bit-perfect or float hi-res output).
 */
@UnstableApi
internal class MasteringSourceTap {
    private var samples = DoubleArray(0)

    fun process(input: ByteBuffer, encoding: Int, channels: Int, sampleRate: Int, processorRuns: Boolean) {
        val range = AppSettings.dynamicRangeMeterEnabled.value
        val loudness = !processorRuns && AppSettings.isLoudnessMeterActive()
        val peak = !processorRuns && AppSettings.truePeakMeterEnabled.value
        if (!range && !loudness && !peak) return
        val bytes = PcmCodec.bytesPerSample(encoding)
        if (bytes == 0 || channels <= 0 || sampleRate <= 0) return
        val source = input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val frames = source.remaining() / (bytes * channels)
        if (samples.size < frames * channels) samples = DoubleArray(frames * channels)
        for (i in 0 until frames * channels) samples[i] = PcmCodec.read(source, encoding)
        if (range) MasteringMeters.pushSource(samples, frames, channels, sampleRate)
        if (loudness || peak) {
            MasteringMeters.pushOutput(samples, frames, channels, sampleRate, loudness, peak)
        }
    }
}
