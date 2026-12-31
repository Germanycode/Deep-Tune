package io.github.germanycode.deeptune

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

// Puts FocusDsp into the player, between the MP3 decoder and the phone's audio output.
@androidx.annotation.OptIn(UnstableApi::class)
class FocusAudioProcessor(val dsp: FocusDsp) : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val out = replaceOutputBuffer(inputBuffer.remaining())
        dsp.process(inputBuffer, out)
        out.flip()
    }

    override fun onFlush() {
        dsp.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        dsp.flush()
    }
}
