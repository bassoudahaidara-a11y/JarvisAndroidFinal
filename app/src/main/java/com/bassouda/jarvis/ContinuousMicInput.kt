package com.bassouda.jarvis

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.ParcelFileDescriptor
import java.io.OutputStream
import java.util.Arrays

/**
 * Captation microphone unique et continue pour Android 13+.
 * SpeechRecognizer reçoit le flux PCM par un pipe : il ne doit donc pas
 * ouvrir/fermer lui-même le microphone à chaque phrase.
 */
internal class ContinuousMicInput {
    companion object {
        const val SAMPLE_RATE = 16000
    }

    private val lock = Any()
    private var recorder: AudioRecord? = null
    private var source: ParcelFileDescriptor? = null
    private var sink: ParcelFileDescriptor.AutoCloseOutputStream? = null
    private var worker: Thread? = null

    @Volatile private var running = false
    @Volatile private var muted = false

    fun openRecognitionSource(): ParcelFileDescriptor = synchronized(lock) {
        ensureRecorderLocked()

        // Chaque nouvelle session de reconnaissance reçoit un nouveau pipe,
        // mais AudioRecord continue de capter sans interruption.
        closePipeLocked()
        val pipe = ParcelFileDescriptor.createPipe()
        source = pipe[0]
        sink = ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])
        pipe[0]
    }

    fun setMuted(value: Boolean) {
        muted = value
    }

    private fun ensureRecorderLocked() {
        if (recorder != null && running) return

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        check(minBuffer > 0) { "Format audio 16 kHz indisponible (code $minBuffer)" }

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, 8192)
        )
        check(audioRecord.state == AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            "Impossible d'initialiser le microphone"
        }

        audioRecord.startRecording()
        check(audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
            audioRecord.release()
            "Le microphone n'a pas démarré"
        }

        recorder = audioRecord
        running = true
        worker = Thread({ pumpAudio(audioRecord) }, "Bassouda-Microphone").apply {
            isDaemon = true
            start()
        }
    }

    private fun pumpAudio(audioRecord: AudioRecord) {
        val buffer = ByteArray(2048)
        while (running) {
            val count = try {
                audioRecord.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
            } catch (_: Exception) {
                break
            }
            if (count <= 0) {
                if (!running) break
                continue
            }

            val target: OutputStream? = synchronized(lock) { sink }
            if (target != null) {
                if (muted) Arrays.fill(buffer, 0, count, 0.toByte())
                try {
                    target.write(buffer, 0, count)
                } catch (_: Exception) {
                    // Le recognizer peut fermer son pipe lors d'une erreur.
                    // La captation reste active et un nouveau pipe sera créé.
                }
            }
        }
    }

    private fun closePipeLocked() {
        try { sink?.close() } catch (_: Exception) { }
        sink = null
        try { source?.close() } catch (_: Exception) { }
        source = null
    }

    fun stop() {
        val audioRecord: AudioRecord?
        synchronized(lock) {
            running = false
            closePipeLocked()
            audioRecord = recorder
            recorder = null
        }
        try { audioRecord?.stop() } catch (_: Exception) { }
        try { audioRecord?.release() } catch (_: Exception) { }
        worker?.interrupt()
        worker = null
        muted = false
    }
}
